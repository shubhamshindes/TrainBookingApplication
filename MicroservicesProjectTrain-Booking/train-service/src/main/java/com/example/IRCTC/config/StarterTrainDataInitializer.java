package com.example.IRCTC.config;

import java.util.List;
import java.math.BigDecimal;
import java.util.Map;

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
                fillStarterFares(trainRepository);
                return;
            }

            if (trainRepository.count() == 0) {
                trainRepository.saveAll(List.of(
                        route("Demo Test Express", "Pune", "Mumbai", 35, "225.00"),
                        route("Coastal Connector", "Mumbai Central", "Pune Junction", 180, "225.00"),
                        route("Western Intercity", "Ahmedabad Junction", "Vadodara Junction", 160, "125.00"),
                        route("Heritage Express", "New Delhi", "Jaipur Junction", 170, "280.00"),
                        route("Southern Link", "Bengaluru City", "Chennai Central", 190, "325.00"),
                        route("Eastern Coast", "Kolkata Howrah", "Bhubaneswar", 165, "360.00"),
                        route("Deccan Explorer", "Pune Junction", "Hyderabad Deccan", 175, "420.00"),
                        route("Pune Local Express", "Pune Junction", "Mumbai Central", 180, "225.00"),
                        route("Jaipur Intercity", "Jaipur Junction", "New Delhi", 170, "280.00")
                ));
            }

            fillStarterFares(trainRepository);
            seedMarkerRepository.save(new SeedMarker(STARTER_ROUTES_SEED));
        };
    }

    private static void fillStarterFares(TrainRepository trainRepository) {
        Map<String, BigDecimal> starterFares = Map.of(
                "Demo Test Express", new BigDecimal("225.00"),
                "Coastal Connector", new BigDecimal("225.00"),
                "Western Intercity", new BigDecimal("125.00"),
                "Heritage Express", new BigDecimal("280.00"),
                "Southern Link", new BigDecimal("325.00"),
                "Eastern Coast", new BigDecimal("360.00"),
                "Deccan Explorer", new BigDecimal("420.00"),
                "Pune Local Express", new BigDecimal("225.00"),
                "Jaipur Intercity", new BigDecimal("280.00")
        );
        List<Train> trains = trainRepository.findAll();
        boolean changed = false;
        for (Train train : trains) {
            if (train.getName() == null) {
                continue;
            }
            BigDecimal fare = starterFares.get(train.getName());
            if (fare != null && (train.getFarePerSeat() == null
                    || train.getFarePerSeat().compareTo(BigDecimal.ZERO) <= 0)) {
                train.setFarePerSeat(fare);
                changed = true;
            }
        }
        if (changed) {
            trainRepository.saveAll(trains);
        }
    }

    private static Train route(String name, String source, String destination, int seats, String farePerSeat) {
        Train train = new Train();
        train.setName(name);
        train.setSource(source);
        train.setDestination(destination);
        train.setAvailableSeats(seats);
        train.setFarePerSeat(new BigDecimal(farePerSeat));
        return train;
    }
}
