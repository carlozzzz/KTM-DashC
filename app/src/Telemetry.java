package it.antoniogiudice.ktm690dash;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class Telemetry {
    enum Metric {
        RPM(0x0C, "Giri motore", "giri/min"),
        SPEED(0x0D, "Velocit�", "km/h"),
        COOLANT(0x05, "Liquido", "�C"),
        VOLTAGE(0x42, "Tensione ECU", "V"),
        THROTTLE(0x11, "Farfalla", "%"),
        INTAKE(0x0F, "Aria aspirata", "�C"),
        MIL(0x01, "Spia motore", ""),
        GEAR(-1, "Marcia", ""),
        SIDESTAND(-1, "Cavalletto", "");

        final int pid;
        final String label;
        final String unit;

        Metric(int pid, String label, String unit) {
            this.pid = pid;
            this.label = label;
            this.unit = unit;
        }
    }

    private static final Pattern GEAR_FRAME = Pattern.compile("^129(?:8)?([0-9A-F]{16})$");
    private static final Pattern ADAPTER_VOLTAGE = Pattern.compile("^([0-9]+(?:\\.[0-9]+)?)V$");

    static Double obdValue(Metric metric, String reply) {
        String prefix = String.format(Locale.ROOT, "41%02X", metric.pid);
        int count = metric == Metric.MIL ? 4 : metric == Metric.RPM || metric == Metric.VOLTAGE ? 2 : 1;
        for (String line : reply.split("[\\r\\n]+")) {
            String hex = compact(line);
            if (!hex.startsWith(prefix) || hex.length() < 4 + count * 2
                    || (hex.length() & 1) != 0 || !hex.matches("[0-9A-F]+")) continue;

            int a = Integer.parseInt(hex.substring(4, 6), 16);
            switch (metric) {
                case RPM:
                    return (a * 256 + Integer.parseInt(hex.substring(6, 8), 16)) / 4.0;
                case VOLTAGE:
                    return (a * 256 + Integer.parseInt(hex.substring(6, 8), 16)) / 1000.0;
                case COOLANT:
                case INTAKE:
                    return a - 40.0;
                case THROTTLE:
                    return a * 100.0 / 255;
                case SPEED:
                    return (double) a;
                case MIL:
                    return (a & 0x80) == 0 ? 0.0 : 1.0;
                default:
                    return null;
            }
        }
        return null;
    }

    static Double adapterVoltage(String reply) {
        for (String line : reply.split("[\\r\\n]+")) {
            Matcher match = ADAPTER_VOLTAGE.matcher(compact(line));
            if (match.matches()) return Double.valueOf(match.group(1));
        }
        return null;
    }

    static Boolean engineLamp(boolean connected, Double rpm, Double mil) {
        if (!connected) return null;
        if (mil != null && mil == 1.0) return true;
        if (rpm == null) return null;
        if (rpm == 0.0) return true;
        return mil == null ? null : Boolean.FALSE;
    }

    static boolean gearFresh(boolean connected, long ageMs) {
        return connected && ageMs >= 0 && ageMs <= 3000;
    }

    static Integer gear(String line) {
        Matcher match = GEAR_FRAME.matcher(compact(line));
        if (!match.matches()) return null;
        // On the 2020 690 Enduro R, the first byte's high nibble carries the sensor value.
        int value = Integer.parseInt(match.group(1).substring(0, 1), 16);
        return value <= 6 ? value : null;
    }

    private static String compact(String line) {
        return line.replaceAll("\\s+", "").toUpperCase(Locale.ROOT);
    }
}
