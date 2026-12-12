package com.example.IRCTC.client;

import com.example.IRCTC.dto.UserDto;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

import java.util.Map;

/**
 * Feign Client for inter-service communication with the user-service.
 * Uses Eureka service name "USER-SERVICE" for load-balanced HTTP calls.
 */
@FeignClient(name = "USER-SERVICE", fallback = UserServiceClientFallback.class)
public interface UserServiceClient {

    /** Resolve the caller from their authenticated token. */
    @GetMapping("/user/me")
    ResponseEntity<UserDto> getCurrentUser(
            @RequestHeader("Authorization") String authorization
    );

    /**
     * Fetch a user by ID from the user-service.
     */
    @GetMapping("/user/getUserById/{id}")
    ResponseEntity<Map<String, Object>> getUserById(
            @PathVariable("id") Long id,
            @RequestHeader("Authorization") String authorization
    );
}
