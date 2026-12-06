package com.gt3.race_engineer.ingestor.udp;

import com.gt3.race_engineer.model.dto.TelemetrySnapshot;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.Optional;

public final class AccPacketDecoder {
    // Constants for what we send to ACC
    public static final byte MSG_REGISTER_COMMAND_APPLICATION = 1;
    public static final byte PROTOCOL_VERSION = 4;

    // Constants for what ACC sends back to us
    public static final byte INBOUND_REGISTRATION_RESULT = 1;
    public static final byte INBOUND_REALTIME_UPDATE = 2;
    public static final byte INBOUND_REALTIME_CAR_UPDATE = 3;

    private AccPacketDecoder() {

    }

    /** Builds the UDP handshake packet to register with ACC Broadcasting v4. */
    public static byte[] buildRegistrationPacket(String displayName, String connectionPassword, int updateIntervalMs,
            String commandPassword) {

        byte[] nameBytes = displayName.getBytes(StandardCharsets.UTF_8);
        byte[] connPwBytes = connectionPassword.getBytes(StandardCharsets.UTF_8);
        byte[] cmdPwBytes = commandPassword.getBytes(StandardCharsets.UTF_8);

        int size = 1 + 1 + 2 + nameBytes.length + 2 + connPwBytes.length + 4 + 2 + cmdPwBytes.length;

        ByteBuffer buf = ByteBuffer.allocate(size).order(ByteOrder.LITTLE_ENDIAN);
        buf.put(MSG_REGISTER_COMMAND_APPLICATION);
        buf.put(PROTOCOL_VERSION);
        writeString(buf, nameBytes);
        writeString(buf, connPwBytes);
        buf.putInt(updateIntervalMs);
        writeString(buf, cmdPwBytes);
        return buf.array();
    }

    /** Decodes a REALTIME_CAR_UPDATE (type 3) packet into a TelemetrySnapshot. */
    public static Optional<TelemetrySnapshot> decodeCarUpdate(byte[] data, int length) {
        if (length < 28 || data[0] != INBOUND_REALTIME_CAR_UPDATE) {
            return Optional.empty();
        }

        ByteBuffer buf = ByteBuffer.wrap(data, 0, length).order(ByteOrder.LITTLE_ENDIAN);
        buf.get(); // skip packet type (3)

        int carIndex = Short.toUnsignedInt(buf.getShort());
        buf.getShort(); // driverIndex
        buf.get(); // driverCount

        int gear = Byte.toUnsignedInt(buf.get()) - 1; // ACC sends 0=R, 1=N, 2=1st -> -1=R, 0=N, 1=1st

        buf.getFloat(); // worldPosX
        buf.getFloat(); // worldPosY
        buf.getFloat(); // yaw

        int locationcode = Byte.toUnsignedInt(buf.get());
        int speedKmh = Short.toUnsignedInt(buf.getShort());

        buf.getShort(); // position
        buf.getShort(); // cupPosition
        buf.getShort(); // trackPosition
        buf.getFloat(); // splinePosition

        int laps = Short.toUnsignedInt(buf.getShort());
        buf.getInt(); // delta

        int currentLapTimeMs = 0;
        if (buf.remaining() > 0) {
            skipLapInfo(buf); // bestSessionLap
            skipLapInfo(buf); // lastLap
            if (buf.remaining() >= 4) {
                currentLapTimeMs = buf.getInt(); // currentLap.laptimesMs
            }

        }

        return Optional.of(
                new TelemetrySnapshot(carIndex, gear, speedKmh, laps, currentLapTimeMs, mapLocation(locationcode)));

    }

    private static void writeString(ByteBuffer buf, byte[] utf8Bytes) {
        buf.putShort((short) utf8Bytes.length);
        buf.put(utf8Bytes);
    }

    private static void skipLapInfo(ByteBuffer buf) {
        if (buf.remaining() < 9) {
            return;
        }
        buf.getInt(); // laptimeMs
        buf.getShort(); // carIndex
        buf.getShort(); // driverIndex
        int splitCount = Byte.toUnsignedInt(buf.get());
        int bytesToSkip = (splitCount * 4) + 4; // splits + 4 boolean flags
        if (buf.remaining() >= bytesToSkip) {
            buf.position(buf.position() + bytesToSkip);
        }
    }

    private static String mapLocation(int code) {
        return switch (code) {
            case 1 -> "Track";
            case 2 -> "PITLANE";
            case 3 -> "PIT_ENTRY";
            case 4 -> "PIT_EXIT";
            default -> "NONE";
        };
    }
}
