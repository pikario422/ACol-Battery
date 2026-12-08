package cn.astriafr.acobattery.daemon;

/** Narrow quirks verified on the REDMI K80 Pro (miro), not all Xiaomi gauges. */
final class DeviceBatteryProfile {
    static boolean isK80Pro(String manufacturer,String device,String model) {
        return "Xiaomi".equalsIgnoreCase(manufacturer)
            && ("miro".equals(device)||"24122RKC7C".equals(model));
    }

    // This firmware exposes discharge-positive current through both sysfs and
    // BatteryManager. Convert to Android's charging-positive convention first.
    static double androidCurrent(double microamps,boolean k80Pro) {
        return k80Pro?-microamps:microamps;
    }

    static Integer capacityMah(String microampHours) {
        try {
            long value=Long.parseLong(microampHours.trim());
            return value>=1_000_000&&value<=20_000_000?(int)((value+500)/1000):null;
        } catch(Exception ignored){return null;}
    }
}
