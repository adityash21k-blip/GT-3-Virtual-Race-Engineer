package com.gt3.race_engineer.ingestor.udp;

import com.gt3.race_engineer.model.dto.TelemetrySnapshot;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.SocketTimeoutException;
import java.util.Optional;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

@Component
public class AccUdpListener {
    private static final Logger log = LoggerFactory.getLogger(AccUdpListener.class);
    private static final int BUFFER_SIZE = 4069;

    @Value("${acc.broadcasting.host:127.0.0.1}")
    private String host;

    @Value("${acc.broadcasting.port:9000}")
    private int port;

    @Value("${acc.broadcasting.connection-password:asd}")
    private String connectionPassword;

    @Value("${acc.broadcasting.command-password:}")
    private String commandPassword;

    private final AtomicBoolean running = new AtomicBoolean(false);
    private final ExecutorService executor = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "acc-udp-listener");
        t.setDaemon(true);
        return t;
    });

    @PostConstruct
    public void start() {
        running.set(true);
        executor.submit(this::listenLoop);
    }

    @PreDestroy
    public void stop() {
        running.set(false);
        executor.shutdownNow();
    }

    private void listenLoop() {
        try (DatagramSocket socket = new DatagramSocket()) {
            socket.setSoTimeout(2000);
            InetAddress address = InetAddress.getByName(host);

            byte[] regPacket = AccPacketDecoder.buildRegistrationPacket("GT3RaceEngineer", connectionPassword, 250,
                    commandPassword);
            socket.send(new DatagramPacket(regPacket, regPacket.length, address, port));
            log.info("Sent ACC registration packet to {}:{}", host, port);

            byte[] buffer = new byte[BUFFER_SIZE];
            while (running.get()) {
                DatagramPacket packet = new DatagramPacket(buffer, buffer.length);

                try {
                    socket.receive(packet);
                    handlePacket(packet.getData(), packet.getLength());
                } catch (SocketTimeoutException ignored) {
                    // Normal when ACC isn't sending yet; keep checking running flag
                } catch (Exception e) {
                    log.warn("Error handling ACC UDP packet: {}", e.getMessage());
                }
            }
        } catch (Exception e) {
            if (running.get()) {
                log.error("ACC UDP listener failed: {}", e.getMessage(), e);
            }
        }
    }

    private void handlePacket(byte[] data, int length) {
        if (length <= 0) {
            return;
        }
        byte packetType = data[0];
        switch (packetType) {
            case AccPacketDecoder.INBOUND_REGISTRATION_RESULT ->
                log.info("ACC registration response recieved ({} bytes)", length);
            case AccPacketDecoder.INBOUND_REALTIME_CAR_UPDATE -> {
                Optional<TelemetrySnapshot> snapshot = AccPacketDecoder.decodeCarUpdate(data, length);
                snapshot.ifPresent(
                        s -> log.info("Car {} | Gear: {} | Speed: {} km/h | Laps: {} | LapTime: {} ms | Loc: {}",
                                s.carIndex(), s.gear(), s.speedKmh(), s.laps(), s.currentLapTimeMs(), s.carLocation()));
            }
            default -> {
                // Ignore other ACC packet types (session info, entry list, track data) for now
            }
        }
    }
}
