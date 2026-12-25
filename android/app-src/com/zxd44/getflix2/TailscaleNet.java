package com.zxd44.getflix2;

import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.List;

public final class TailscaleNet {
    public static final class NetInfo {
        public final String tailscaleIp;
        public final String lanIp;
        public final List<String> details;

        NetInfo(String tailscaleIp, String lanIp, List<String> details) {
            this.tailscaleIp = tailscaleIp;
            this.lanIp = lanIp;
            this.details = details;
        }

        public String primaryIp() {
            return tailscaleIp != null ? tailscaleIp : (lanIp != null ? lanIp : "127.0.0.1");
        }
    }

    private TailscaleNet() {}

    public static boolean isTailscale(byte[] b) {
        return b != null && b.length == 4 && (b[0] & 0xFF) == 100 && ((b[1] & 0xFF) & 0xC0) == 64;
    }

    private static boolean isPrivateLan(byte[] b) {
        if (b == null || b.length != 4) return false;
        int a = b[0] & 0xFF;
        int c = b[1] & 0xFF;
        return a == 10 || (a == 192 && c == 168) || (a == 172 && c >= 16 && c <= 31);
    }

    public static NetInfo inspect() {
        String ts = null;
        String lan = null;
        List<String> details = new ArrayList<>();
        try {
            Enumeration<NetworkInterface> ifaces = NetworkInterface.getNetworkInterfaces();
            while (ifaces != null && ifaces.hasMoreElements()) {
                NetworkInterface nif = ifaces.nextElement();
                if (!nif.isUp() || nif.isLoopback()) continue;
                Enumeration<InetAddress> addrs = nif.getInetAddresses();
                while (addrs.hasMoreElements()) {
                    InetAddress addr = addrs.nextElement();
                    if (!(addr instanceof Inet4Address) || addr.isLoopbackAddress()) continue;
                    byte[] raw = addr.getAddress();
                    String ip = addr.getHostAddress();
                    if (isTailscale(raw)) {
                        if (ts == null) ts = ip;
                        details.add("Tailscale (" + nif.getName() + "): " + ip);
                    } else if (isPrivateLan(raw)) {
                        if (lan == null) lan = ip;
                        details.add("LAN (" + nif.getName() + "): " + ip);
                    }
                }
            }
        } catch (Exception ignored) {
        }
        return new NetInfo(ts, lan, details);
    }
}
