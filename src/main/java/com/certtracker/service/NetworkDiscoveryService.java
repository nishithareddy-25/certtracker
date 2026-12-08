package com.certtracker.service;

import com.certtracker.entity.EndpointDevice;
import com.certtracker.entity.NetworkDevice;
import com.certtracker.entity.ServerNode;
import com.certtracker.repository.EndpointDeviceRepository;
import com.certtracker.repository.NetworkDeviceRepository;
import com.certtracker.repository.ServerNodeRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.time.LocalDateTime;
import java.util.Enumeration;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

@Service
public class NetworkDiscoveryService {

    @Autowired
    private EndpointDeviceRepository endpointDeviceRepository;

    @Autowired
    private NetworkDeviceRepository networkDeviceRepository;

    @Autowired
    private ServerNodeRepository serverNodeRepository;

    private volatile boolean scanning = false;

    // Prathi 60 seconds ki Network/Subnet, Router, Server, mariyu Endpoints ni auto-discover chestundi
    @Scheduled(fixedRate = 60000, initialDelay = 3000)
    public void scanNetworkAndAutoAdd() {
        if (scanning) {
            return;
        }
        scanning = true;
        try {
            scanNetworkAndAutoAddInternal();
        } finally {
            scanning = false;
        }
    }

    private void scanNetworkAndAutoAddInternal() {
        String localIp = detectLocalIpv4();
        if (localIp == null) {
            System.out.println("[AUTO-DISCOVERY] No active local network found.");
            return;
        }

        String subnet = localIp.substring(0, localIp.lastIndexOf('.') + 1); // e.g., "192.168.0."
        String networkCidr = subnet + "0/24";                                // e.g., "192.168.0.0/24"
        String gatewayIp = subnet + "1";                                     // e.g., "192.168.0.1"

        // Gateway ping latency measure chesi Network & Router ki update chestundi
        long gatewayLatencyMs = measurePingMs(gatewayIp);
        long networkLatencyMs = gatewayLatencyMs > 0 ? gatewayLatencyMs : 1L;
        registerOrUpdateNetworkSubnet(networkCidr, gatewayIp, networkLatencyMs);

        System.out.println("[AUTO-DISCOVERY] Scanning " + networkCidr + " | Server: " + localIp + " | Gateway: " + gatewayIp);

        boolean isWindows = System.getProperty("os.name", "").toLowerCase().contains("win");
        ExecutorService executor = Executors.newFixedThreadPool(40);

        for (int i = 1; i <= 254; i++) {
            final String ip = subnet + i;
            executor.submit(() -> {
                try {
                    long start = System.currentTimeMillis();
                    ProcessBuilder pb = isWindows
                            ? new ProcessBuilder("ping", "-n", "1", "-w", "500", ip)
                            : new ProcessBuilder("ping", "-c", "1", "-W", "1", ip);
                    Process p = pb.start();
                    int exitCode = p.waitFor();
                    long elapsedMs = Math.max(1L, System.currentTimeMillis() - start);

                    if (exitCode == 0 || ip.equals(localIp)) {
                        InetAddress addr = InetAddress.getByName(ip);
                        String host = addr.getCanonicalHostName();

                        if (ip.equals(gatewayIp)) {
                            long latency = (exitCode == 0) ? elapsedMs : networkLatencyMs;
                            registerOrUpdateRouter(ip, host, latency);
                            registerOrUpdateNetworkSubnet(networkCidr, gatewayIp, latency);
                        } else if (ip.equals(localIp)) {
                            registerOrUpdateServerNode(ip, host);
                        } else {
                            registerOrUpdateEndpoint(ip, host);
                        }
                    }
                } catch (Exception ignored) {
                }
            });
        }
        executor.shutdown();
        try {
            if (!executor.awaitTermination(15, TimeUnit.SECONDS)) {
                executor.shutdownNow();
            }
        } catch (InterruptedException ie) {
            executor.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }

    private long measurePingMs(String ip) {
        long start = System.currentTimeMillis();
        boolean isWindows = System.getProperty("os.name", "").toLowerCase().contains("win");
        try {
            ProcessBuilder pb = isWindows
                    ? new ProcessBuilder("ping", "-n", "1", "-w", "500", ip)
                    : new ProcessBuilder("ping", "-c", "1", "-W", "1", ip);
            Process p = pb.start();
            int exitCode = p.waitFor();
            if (exitCode == 0) {
                return Math.max(1L, System.currentTimeMillis() - start);
            }
        } catch (Exception ignored) {
        }
        return -1L;
    }

    private String detectLocalIpv4() {
        try {
            Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();
            while (interfaces.hasMoreElements()) {
                NetworkInterface ni = interfaces.nextElement();
                if (!ni.isUp() || ni.isLoopback() || ni.isVirtual()) {
                    continue;
                }

                Enumeration<InetAddress> addresses = ni.getInetAddresses();
                while (addresses.hasMoreElements()) {
                    InetAddress addr = addresses.nextElement();
                    if (addr instanceof Inet4Address && addr.isSiteLocalAddress()) {
                        return addr.getHostAddress();
                    }
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return null;
    }

    // 1A. Network / Subnet (e.g. 192.168.0.0/24) -> network_devices
    private synchronized void registerOrUpdateNetworkSubnet(String networkCidr, String gatewayIp, long responseTimeMs) {
        List<NetworkDevice> existingDevices = networkDeviceRepository.findAll();

        NetworkDevice netEntry = existingDevices.stream()
                .filter(d -> networkCidr.equals(d.getIpAddress()))
                .findFirst()
                .orElse(null);

        if (netEntry == null) {
            NetworkDevice newNet = new NetworkDevice();
            newNet.setDeviceName("LAN-Subnet (" + networkCidr + ")");
            newNet.setDeviceType("NETWORK");
            newNet.setIpAddress(networkCidr);
            newNet.setLocation("Gateway: " + gatewayIp);
            newNet.setStatus("UP");
            newNet.setResponseTime(responseTimeMs);
            newNet.setLastChecked(LocalDateTime.now());

            networkDeviceRepository.save(newNet);
            System.out.println("[AUTO-DISCOVERY] Network added to network_devices: " + networkCidr + " (" + responseTimeMs + " ms)");
        } else {
            netEntry.setStatus("UP");
            netEntry.setResponseTime(responseTimeMs);
            netEntry.setLastChecked(LocalDateTime.now());
            networkDeviceRepository.save(netEntry);
        }
    }

    // 1B. Router / Gateway (e.g. 192.168.0.1) -> network_devices
    private synchronized void registerOrUpdateRouter(String ip, String host, long responseTimeMs) {
        List<NetworkDevice> existingRouters = networkDeviceRepository.findAll();

        NetworkDevice router = existingRouters.stream()
                .filter(r -> ip.equals(r.getIpAddress()))
                .findFirst()
                .orElse(null);

        if (router == null) {
            NetworkDevice newRouter = new NetworkDevice();
            newRouter.setDeviceName("Gateway-Router");
            newRouter.setDeviceType("ROUTER");
            newRouter.setIpAddress(ip);
            newRouter.setLocation("Auto-Detected LAN/Wi-Fi");
            newRouter.setStatus("UP");
            newRouter.setResponseTime(responseTimeMs);
            newRouter.setLastChecked(LocalDateTime.now());

            networkDeviceRepository.save(newRouter);
            System.out.println("[AUTO-DISCOVERY] Router added to network_devices: " + ip + " (" + responseTimeMs + " ms)");
        } else {
            router.setStatus("UP");
            router.setResponseTime(responseTimeMs);
            router.setLastChecked(LocalDateTime.now());
            networkDeviceRepository.save(router);
        }
    }

    // 2. Main Server Laptop -> server_nodes
    private synchronized void registerOrUpdateServerNode(String ip, String host) {
        List<ServerNode> existingServers = serverNodeRepository.findAll();

        ServerNode server = existingServers.stream()
                .filter(s -> ip.equals(s.getIpAddress()))
                .findFirst()
                .orElse(null);

        if (server == null) {
            ServerNode newServer = new ServerNode();
            newServer.setHostname(host);
            newServer.setIpAddress(ip);
            newServer.setEnvironment("LOCAL-LAN");
            newServer.setOperatingSystem(System.getProperty("os.name"));
            newServer.setCpuCores(Runtime.getRuntime().availableProcessors());
            newServer.setCpuUsage(0.0);
            newServer.setMemoryUsage(0.0);
            newServer.setDiskUsage(0.0);
            newServer.setStatus("UP");
            newServer.setUptime("Active");
            newServer.setLastChecked(LocalDateTime.now());

            serverNodeRepository.save(newServer);
            System.out.println("[AUTO-DISCOVERY] Server added to server_nodes: " + host + " (" + ip + ")");
        } else {
            server.setStatus("UP");
            server.setLastChecked(LocalDateTime.now());
            serverNodeRepository.save(server);
        }
    }

    // 3. Other LAN Devices / Endpoints -> endpoint_devices
    private synchronized void registerOrUpdateEndpoint(String ip, String host) {
        List<EndpointDevice> allDevices = endpointDeviceRepository.findAll();

        EndpointDevice existing = allDevices.stream()
                .filter(d -> (d.getIpAddress() != null && d.getIpAddress().startsWith(ip))
                        || (d.getHostname() != null && !host.equals(ip) && d.getHostname().equalsIgnoreCase(host)))
                .findFirst()
                .orElse(null);

        if (existing == null) {
            EndpointDevice newDev = new EndpointDevice();
            String cleanName = host.equals(ip) ? "LAN-Device-" + ip.substring(ip.lastIndexOf('.') + 1) : host;

            newDev.setEmployeeId(Long.parseLong(ip.substring(ip.lastIndexOf('.') + 1)));
            newDev.setEmployeeName("Auto-Discovered");
            newDev.setDeviceName(cleanName);
            newDev.setHostname(host);
            newDev.setIpAddress(ip);
            newDev.setOperatingSystem("Network Host (Auto-Detected)");
            newDev.setStatus("ONLINE");
            newDev.setCpuUsage(0.0);
            newDev.setMemoryUsage(0.0);
            newDev.setDiskUsage(0.0);

            endpointDeviceRepository.save(newDev);
            System.out.println("[AUTO-DISCOVERY] Endpoint added to endpoint_devices: " + cleanName + " (" + ip + ")");
        } else {
            existing.setStatus("ONLINE");
            endpointDeviceRepository.save(existing);
        }
    }

    // 75 seconds varaku update rakapothe endpoints ni OFFLINE mark chestundi
    @Scheduled(fixedRate = 30000, initialDelay = 20000)
    public void markOfflineDevices() {
        LocalDateTime cutoff = LocalDateTime.now().minusSeconds(75);
        List<EndpointDevice> allDevices = endpointDeviceRepository.findAll();

        for (EndpointDevice dev : allDevices) {
            if ("ONLINE".equals(dev.getStatus()) && dev.getLastChecked() != null && dev.getLastChecked().isBefore(cutoff)) {
                dev.setStatus("OFFLINE");
                endpointDeviceRepository.save(dev);
                System.out.println("[STATUS] Marked OFFLINE: " + dev.getDeviceName());
            }
        }
    }
}
