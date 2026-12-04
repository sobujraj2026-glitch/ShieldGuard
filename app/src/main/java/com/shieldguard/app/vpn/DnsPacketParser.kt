package com.shieldguard.app.vpn

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer

data class ParsedDnsPacket(
    val srcIp: ByteArray,
    val dstIp: ByteArray,
    val srcPort: Int,
    val dstPort: Int,
    val dnsPayload: ByteArray,
    val queryDomain: String,
    val queryType: Int
)

object DnsPacketParser {

    fun parseIpv4UdpDns(packet: ByteArray, length: Int): ParsedDnsPacket? {
        if (length < 28) return null
        val version = (packet[0].toInt() ushr 4) and 0x0F
        if (version != 4) return null

        val ihl = (packet[0].toInt() and 0x0F) * 4
        if (ihl < 20 || length < ihl + 8) return null

        val protocol = packet[9].toInt() and 0xFF
        if (protocol != 17) return null // UDP only

        val srcIp = packet.copyOfRange(12, 16)
        val dstIp = packet.copyOfRange(16, 20)

        val srcPort = ((packet[ihl].toInt() and 0xFF) shl 8) or (packet[ihl + 1].toInt() and 0xFF)
        val dstPort = ((packet[ihl + 2].toInt() and 0xFF) shl 8) or (packet[ihl + 3].toInt() and 0xFF)
        if (dstPort != 53) return null

        val udpLength = ((packet[ihl + 4].toInt() and 0xFF) shl 8) or (packet[ihl + 5].toInt() and 0xFF)
        val dnsStart = ihl + 8
        val dnsLen = minOf(udpLength - 8, length - dnsStart)
        if (dnsLen < 12) return null

        val dnsPayload = packet.copyOfRange(dnsStart, dnsStart + dnsLen)
        val (domain, qType) = extractQueryDomain(dnsPayload) ?: return null

        return ParsedDnsPacket(
            srcIp = srcIp,
            dstIp = dstIp,
            srcPort = srcPort,
            dstPort = dstPort,
            dnsPayload = dnsPayload,
            queryDomain = domain,
            queryType = qType
        )
    }

    private fun extractQueryDomain(dns: ByteArray): Pair<String, Int>? {
        if (dns.size < 13) return null
        var idx = 12
        val sb = StringBuilder()
        while (idx < dns.size) {
            val labelLen = dns[idx].toInt() and 0xFF
            if (labelLen == 0) {
                idx++
                break
            }
            if ((labelLen and 0xC0) != 0 || idx + 1 + labelLen > dns.size) {
                return null
            }
            if (sb.isNotEmpty()) sb.append('.')
            sb.append(String(dns, idx + 1, labelLen, Charsets.US_ASCII))
            idx += 1 + labelLen
        }
        if (sb.isEmpty() || idx + 4 > dns.size) return null
        val qType = ((dns[idx].toInt() and 0xFF) shl 8) or (dns[idx + 1].toInt() and 0xFF)
        return sb.toString() to qType
    }

    /**
     * Builds a DNS response pointing the blocked domain to 0.0.0.0 (for A) or NXDOMAIN (for other types).
     */
    fun buildBlockedDnsResponse(query: ByteArray, qType: Int): ByteArray {
        val out = ByteArrayOutputStream()
        // Transaction ID
        out.write(query[0].toInt())
        out.write(query[1].toInt())

        val isIpv4Query = (qType == 1)
        // Flags: QR=1, RD=1, RA=1; RCODE=0 (NOERROR) for 0.0.0.0, or RCODE=3 (NXDOMAIN)
        out.write(0x81)
        out.write(if (isIpv4Query) 0x80 else 0x83)

        // QDCOUNT = 1
        out.write(0x00); out.write(0x01)
        // ANCOUNT = 1 if A record else 0
        out.write(0x00); out.write(if (isIpv4Query) 0x01 else 0x00)
        // NSCOUNT = 0, ARCOUNT = 0
        out.write(0x00); out.write(0x00)
        out.write(0x00); out.write(0x00)

        // Copy original Question section
        var idx = 12
        while (idx < query.size && query[idx].toInt() != 0) {
            val len = query[idx].toInt() and 0xFF
            idx += 1 + len
        }
        val questionEnd = minOf(idx + 5, query.size)
        out.write(query, 12, questionEnd - 12)

        if (isIpv4Query) {
            // Answer: pointer to offset 12 (0xC00C), Type A (1), Class IN (1), TTL 60s, RDLENGTH 4, 0.0.0.0
            out.write(byteArrayOf(
                0xC0.toByte(), 0x0C,
                0x00, 0x01,
                0x00, 0x01,
                0x00, 0x00, 0x00, 0x3C,
                0x00, 0x04,
                0x00, 0x00, 0x00, 0x00
            ))
        }
        return out.toByteArray()
    }

    fun wrapUdpIpv4Packet(
        srcIp: ByteArray,
        dstIp: ByteArray,
        srcPort: Int,
        dstPort: Int,
        payload: ByteArray
    ): ByteArray {
        val totalLen = 20 + 8 + payload.size
        val buf = ByteBuffer.allocate(totalLen)

        // IPv4 Header (20 bytes)
        buf.put(0x45.toByte()) // Version 4, IHL 5
        buf.put(0x00.toByte()) // TOS
        buf.putShort(totalLen.toShort())
        buf.putShort(0) // Identification
        buf.putShort(0x4000.toShort()) // Don't Fragment
        buf.put(64.toByte()) // TTL
        buf.put(17.toByte()) // Protocol UDP
        buf.putShort(0) // Header checksum placeholder
        buf.put(srcIp)
        buf.put(dstIp)

        // Compute IPv4 Header Checksum
        val raw = buf.array()
        val ipChecksum = ipv4Checksum(raw, 0, 20)
        raw[10] = ((ipChecksum ushr 8) and 0xFF).toByte()
        raw[11] = (ipChecksum and 0xFF).toByte()

        // UDP Header (8 bytes, checksum 0 allowed for IPv4)
        buf.putShort(srcPort.toShort())
        buf.putShort(dstPort.toShort())
        buf.putShort((8 + payload.size).toShort())
        buf.putShort(0)
        buf.put(payload)

        return raw
    }

    private fun ipv4Checksum(data: ByteArray, offset: Int, length: Int): Int {
        var sum = 0
        var i = offset
        while (i < offset + length) {
            val word = ((data[i].toInt() and 0xFF) shl 8) or (data[i + 1].toInt() and 0xFF)
            sum += word
            if ((sum and 0xFFFF0000.toInt()) != 0) {
                sum = (sum and 0xFFFF) + (sum ushr 16)
            }
            i += 2
        }
        return sum.inv() and 0xFFFF
    }
}
