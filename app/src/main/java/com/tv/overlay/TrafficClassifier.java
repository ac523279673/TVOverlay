package com.tv.overlay;

/* JADX INFO: loaded from: classes.dex */
final class TrafficClassifier {
    static final int CLASS_INVALID = -1;
    static final int CLASS_LAN = 0;
    static final int CLASS_WAN = 1;

    private TrafficClassifier() {
    }

    static boolean isPrivate(byte[] addr) {
        if (addr == null) {
            return false;
        }
        if (addr.length == 4) {
            return isPrivateV4(addr, 0);
        }
        if (addr.length != 16) {
            return false;
        }
        boolean mapped = true;
        for (int i = 0; i < 10; i++) {
            if (addr[i] != 0) {
                mapped = false;
                break;
            }
        }
        if (mapped && (addr[10] & 255) == 255 && (addr[11] & 255) == 255) {
            return isPrivateV4(addr, 12);
        }
        boolean loopback = true;
        for (int i2 = 0; i2 < 15; i2++) {
            if (addr[i2] != 0) {
                loopback = false;
                break;
            }
        }
        if (!loopback || addr[15] != 1) {
            int b0 = addr[0] & 255;
            int b1 = 255 & addr[1];
            if ((b0 & 254) == 252) {
                return true;
            }
            if (b0 != 254 || (b1 & 192) != 128) {
                return false;
            }
            return true;
        }
        return true;
    }

    private static boolean isPrivateV4(byte[] addr, int off) {
        int a = addr[off] & 255;
        int b = addr[off + 1] & 255;
        int i = addr[off + 2] & 255;
        if (a == 10) {
            return true;
        }
        if (a == 172 && b >= 16 && b <= 31) {
            return true;
        }
        if ((a == 192 && b == 168) || a == 127) {
            return true;
        }
        return a == 169 && b == 254;
    }

    static boolean isPrivateIpv4String(String ip) {
        byte[] addr = parseIpv4String(ip);
        return addr != null && isPrivateV4(addr, 0);
    }

    static byte[] parseIpv4String(String ip) {
        if (ip == null) {
            return null;
        }
        String[] p = ip.split("\\.");
        if (p.length != 4) {
            return null;
        }
        byte[] out = new byte[4];
        for (int i = 0; i < 4; i++) {
            try {
                int v = Integer.parseInt(p[i]);
                if (v < 0 || v > 255) {
                    return null;
                }
                out[i] = (byte) v;
            } catch (Throwable th) {
                return null;
            }
        }
        return out;
    }

    static boolean isUnspecified(byte[] addr) {
        if (addr == null) {
            return true;
        }
        for (byte b : addr) {
            if (b != 0) {
                return false;
            }
        }
        return true;
    }

    static int classifyProcNetRemote(String str, boolean z) {
        int iLastIndexOf;
        if (str == null || (iLastIndexOf = str.lastIndexOf(58)) <= 0) {
            return -1;
        }
        String strSubstring = str.substring(0, iLastIndexOf);
        str.substring(iLastIndexOf + 1).equalsIgnoreCase("0000");
        byte[] procNetIpv6 = z ? parseProcNetIpv6(strSubstring) : parseProcNetIpv4(strSubstring);
        if (procNetIpv6 == null || isUnspecified(procNetIpv6)) {
            return -1;
        }
        return !isPrivate(procNetIpv6) ? 1 : 0;
    }

    private static byte[] parseProcNetIpv4(String hex) {
        if (hex == null || hex.length() != 8) {
            return null;
        }
        try {
            long v = Long.parseLong(hex, 16);
            return new byte[]{(byte) (v & 255), (byte) ((v >> 8) & 255), (byte) ((v >> 16) & 255), (byte) (255 & (v >> 24))};
        } catch (Throwable th) {
            return null;
        }
    }

    private static byte[] parseProcNetIpv6(String hex) {
        if (hex == null || hex.length() != 32) {
            return null;
        }
        byte[] out = new byte[16];
        for (int w = 0; w < 4; w++) {
            try {
                long v = Long.parseLong(hex.substring(w * 8, (w * 8) + 8), 16);
                int base = w * 4;
                out[base] = (byte) (v & 255);
                out[base + 1] = (byte) ((v >> 8) & 255);
                out[base + 2] = (byte) ((v >> 16) & 255);
                out[base + 3] = (byte) (255 & (v >> 24));
            } catch (Throwable th) {
                return null;
            }
        }
        return out;
    }
}
