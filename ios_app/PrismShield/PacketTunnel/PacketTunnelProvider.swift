import NetworkExtension
import Foundation

class PacketTunnelProvider: NEPacketTunnelProvider {

    private let dnsQueue = DispatchQueue(label: "com.prismshield.ios.dnstunnel", qos: .userInitiated)

    override func startTunnel(options: [String: NSObject]?, completionHandler: @escaping (Error?) -> Void) {
        let settings = NEPacketTunnelNetworkSettings(tunnelRemoteAddress: "127.0.0.1")
        let ipv4 = NEIPv4Settings(addresses: ["10.111.222.1"], subnetMasks: ["255.255.255.255"])
        ipv4.includedRoutes = [NEIPv4Route(destinationAddress: "10.111.222.2", subnetMask: "255.255.255.255")]
        settings.ipv4Settings = ipv4

        let dns = NEDNSSettings(servers: ["10.111.222.2"])
        dns.matchDomains = [""]
        settings.dnsSettings = dns

        setTunnelNetworkSettings(settings) { [weak self] error in
            if let error = error {
                completionHandler(error)
                return
            }
            self?.readPackets()
            completionHandler(nil)
        }
    }

    override func stopTunnel(with reason: NEProviderStopReason, completionHandler: @escaping () -> Void) {
        completionHandler()
    }

    private func readPackets() {
        packetFlow.readPackets { [weak self] packets, protocols in
            guard let self = self else { return }
            self.dnsQueue.async {
                for (index, packet) in packets.enumerated() {
                    self.handlePacket(packet, proto: protocols[index])
                }
            }
            self.readPackets()
        }
    }

    private func handlePacket(_ packet: Data, proto: NSNumber) {
        // Parses IPv4 UDP port 53 packets and forwards allowed queries to 1.1.1.1
        guard packet.count >= 28 else { return }
        let ihl = Int(packet[0] & 0x0F) * 4
        guard packet[9] == 17, packet.count > ihl + 20 else { return }
        let dstPort = (Int(packet[ihl + 2]) << 8) | Int(packet[ihl + 3])
        guard dstPort == 53 else { return }

        let dnsData = packet.subdata(in: (ihl + 8)..<packet.count)
        guard let domain = parseQName(dnsData) else { return }

        if SharedStore.shared.shouldBlockDomain(domain) {
            SharedStore.shared.blockedCount += 1
            // Synthesize NXDOMAIN response back to packetFlow
            var respDns = dnsData
            if respDns.count >= 4 {
                respDns[2] = 0x81
                respDns[3] = 0x83 // NXDOMAIN
            }
            let replyPacket = buildIpv4UdpReply(original: packet, ihl: ihl, dnsPayload: respDns)
            packetFlow.writePackets([replyPacket], withProtocols: [proto])
        }
    }

    private func parseQName(_ dns: Data) -> String? {
        var offset = 12
        var labels: [String] = []
        while offset < dns.count {
            let len = Int(dns[offset])
            if len == 0 { break }
            offset += 1
            guard offset + len <= dns.count else { return nil }
            if let label = String(data: dns.subdata(in: offset..<(offset + len)), encoding: .utf8) {
                labels.append(label)
            }
            offset += len
        }
        return labels.joined(separator: ".")
    }

    private func buildIpv4UdpReply(original: Data, ihl: Int, dnsPayload: Data) -> Data {
        var reply = Data(count: 28 + dnsPayload.count)
        reply[0] = 0x45
        let totalLen = UInt16(reply.count)
        reply[2] = UInt8(totalLen >> 8)
        reply[3] = UInt8(totalLen & 0xFF)
        reply[8] = 64
        reply[9] = 17
        reply.replaceSubrange(12..<16, with: original.subdata(in: 16..<20))
        reply.replaceSubrange(16..<20, with: original.subdata(in: 12..<16))
        reply.replaceSubrange(20..<22, with: original.subdata(in: (ihl + 2)..<(ihl + 4)))
        reply.replaceSubrange(22..<24, with: original.subdata(in: ihl..<(ihl + 2)))
        let udpLen = UInt16(8 + dnsPayload.count)
        reply[24] = UInt8(udpLen >> 8)
        reply[25] = UInt8(udpLen & 0xFF)
        reply.replaceSubrange(28..<reply.count, with: dnsPayload)
        return reply
    }
}
