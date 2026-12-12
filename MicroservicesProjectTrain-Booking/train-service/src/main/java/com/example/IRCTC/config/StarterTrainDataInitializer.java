package com.example.IRCTC.config;

import java.util.List;

import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.example.IRCTC.entity.SeedMarker;
import com.example.IRCTC.entity.Train;
import com.example.IRCTC.repository.SeedMarkerRepository;
import com.example.IRCTC.repository.TrainRepository;

@Configuration
public class StarterTrainDataInitializer {

    private static final String STARTER_ROUTES_SEED = "starter-routes-v1";

    @Bean
    CommandLineRunner seedStarterRoutes(
            TrainRepository trainRepository,
            SeedMarkerRepository seedMarkerRepository) {
        return args -> {
            if (seedMarkerRepository.existsById(STARTER_ROUTES_SEED)) {
                return;
            }

            if (trainRepository.count() == 0) {
                trainRepository.saveAll(List.of(
                        route("Coastal Connector", "Mumbai Central", "Pune Junction", 180),
                        route("Western Intercity", "Ahmedabad Junction", "Vadodara Junction", 160),
                        route("Heritage Express", "New Delhi", "Jaipur Junction", 170),
                        route("Southern Link", "Bengaluru City", "Chennai Central", 190),
                        route("Eastern Coast", "Kolkata Howrah", "Bhubaneswar", 165),
                        route("Deccan Explorer", "Pune Junction", "Hyderabad Deccan", 175),
                        route("Pune Local Express", "Pune Junction", "Mumbai Central", 180),
                        route("Jaipur Intercity", "Jaipur Junction", "New Delhi", 170)
                ));
            }

            seedMarkerRepository.save(new SeedMarker(STARTER_ROUTES_SEED));
        };
    }

    private static Train route(String name, String source, String destination, int seats) {
        Train train = new Train();
        train.setName(name);
        train.setSource(source);
        train.setDestination(destination);
        train.setAvailableSeats(seats);
        return train;
    }
}
