package com.dca.sejong.common.utils;

import java.util.HashMap;
import java.util.UUID;

/**
 * This class includes a small subset of standard GATT attributes for demonstration purposes.
 */
public class GattAttributes {
    private static HashMap<String, String> attributes = new HashMap();
    public static UUID CLIENT_CHARACTERISTIC_CONFIG = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb");
    /**
     * Services
     */
    public static UUID BLOOD_PRESSURE_SERVICE = UUID.fromString("00001810-0000-1000-8000-00805f9b34fb");
    public static UUID GLUCOSE_SERVICE = UUID.fromString("00001808-0000-1000-8000-00805f9b34fb");
    public static UUID DEVICE_INFORMATION_SERVICE = UUID.fromString("0000180a-0000-1000-8000-00805f9b34fb");
    /**
     * Cnaracteristics
     */
    public static UUID BLOOD_PRESSURE_MEASUREMENT = UUID.fromString("00002A35-0000-1000-8000-00805f9b34fb");
    public static UUID GLUCOSE_MEASUREMNET = UUID.fromString("00002A18-0000-1000-8000-00805f9b34fb");
    public static UUID GLUCOSE_RACP = UUID.fromString("00002A52-0000-1000-8000-00805f9b34fb");
    public static UUID GLUCOSE_CONTEXT = UUID.fromString("00002A34-0000-1000-8000-00805f9b34fb");
    public static UUID MANUFACTURER_NAME_STRING = UUID.fromString("00002a29-0000-1000-8000-00805f9b34fb");
    static {
        // Services.
        attributes.put(BLOOD_PRESSURE_SERVICE.toString(), "Blood Pressure Service");
        attributes.put(GLUCOSE_SERVICE.toString(), "Glucose Service");
        attributes.put(DEVICE_INFORMATION_SERVICE.toString(), "Device Information Service");
        // Characteristics.
        attributes.put(BLOOD_PRESSURE_MEASUREMENT.toString(), "Blood Pressure Measurement");
        attributes.put(GLUCOSE_MEASUREMNET.toString(), "Glucose Measurement");
        attributes.put(GLUCOSE_RACP.toString(), "Glucose Racp");
        attributes.put(GLUCOSE_CONTEXT.toString(), "Glucose Context");
        attributes.put(MANUFACTURER_NAME_STRING.toString(), "Manufacturer Name String");
    }

    public static String lookup(String uuid, String defaultName) {
        String name = attributes.get(uuid);
        return name == null ? defaultName : name;
    }
}
