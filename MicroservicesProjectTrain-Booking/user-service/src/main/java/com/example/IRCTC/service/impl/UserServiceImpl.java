package com.example.IRCTC.service.impl;

import com.example.IRCTC.entity.User;
import com.example.IRCTC.entity.AdminBootstrapMarker;
import com.example.IRCTC.enums.Role;
import com.example.IRCTC.exceptions.UserNotFoundException;
import com.example.IRCTC.repository.AdminBootstrapRepository;
import com.example.IRCTC.repository.LoginVerificationChallengeRepository;
import com.example.IRCTC.repository.PhoneVerificationChallengeRepository;
import com.example.IRCTC.repository.UserRepository;
import com.example.IRCTC.service.UserService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

@Service
public class UserServiceImpl implements UserService {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private AdminBootstrapRepository adminBootstrapRepository;

    @Autowired
    private PhoneVerificationChallengeRepository phoneVerificationChallengeRepository;

    @Autowired
    private LoginVerificationChallengeRepository loginVerificationChallengeRepository;

    @Value("${app.security.admin-bootstrap-token:}")
    private String adminBootstrapToken;

    private static final String INITIAL_ADMIN_MARKER = "initial-admin-created";

    private static final Logger logger = LoggerFactory.getLogger(UserServiceImpl.class);
    private static final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    @Override
    public List<User> getAllUsers() {
        logger.info("Fetching all users...");
        return userRepository.findAll();
    }

    @Override
    public Optional<User> getUserById(Long id) {
        logger.info("Fetching user with ID: {}", id);
        return userRepository.findById(id);
    }

    @Override
    public User findByUserName(String userName) {
        logger.info("Fetching user with username: {}", userName);
        return userRepository.findByUserNameIgnoreCase(userName.trim())
                .orElseThrow(() -> {
                    logger.error("User not found with username: {}", userName);
                    return new UserNotFoundException("User not found with username: " + userName);
                });
    }

    @Override
    public boolean existsByUserName(String userName) {
        return userRepository.existsByUserNameIgnoreCase(userName);
    }

    @Override
    public boolean existsByUserNameAndIdNot(String userName, Long id) {
        return userRepository.existsByUserNameIgnoreCaseAndIdNot(userName, id);
    }

    @Override
    public Optional<User> findByEmail(String email) {
        logger.info("Fetching user with email: {}", email);
        return userRepository.findByEmail(email);
    }

    @Override
    public boolean existsByEmail(String email) {
        return userRepository.existsByEmail(email);
    }

    @Override
    public User saveNewUser(User user) {
        user.setUserName(user.getUserName().trim().toLowerCase(Locale.ROOT));
        logger.info("Saving new user: {}", user.getUserName());
        user.setPassword(passwordEncoder.encode(user.getPassword()));
        user.setRoles(Arrays.asList(Role.USER));
        User savedUser = userRepository.save(user);
        logger.info("User saved successfully: {}", user.getUserName());
        return savedUser;
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isAdminBootstrapAvailable() {
        return hasStrongAdminBootstrapToken()
                && !adminBootstrapRepository.existsById(INITIAL_ADMIN_MARKER)
                && !userRepository.existsByRolesContaining(Role.ADMIN);
    }

    @Override
    @Transactional
    public User createFirstAdmin(User user, String providedToken) {
        if (!hasStrongAdminBootstrapToken()) {
            throw new IllegalStateException("Set an administrator setup key of at least 32 characters to enable setup");
        }
        if (providedToken == null || !MessageDigest.isEqual(
                adminBootstrapToken.getBytes(StandardCharsets.UTF_8),
                providedToken.getBytes(StandardCharsets.UTF_8))) {
            throw new IllegalArgumentException("The administrator setup key is invalid");
        }
        if (adminBootstrapRepository.existsById(INITIAL_ADMIN_MARKER)
                || userRepository.existsByRolesContaining(Role.ADMIN)) {
            throw new IllegalStateException("Initial administrator setup is already complete");
        }

        // The unique marker is inserted in this transaction so concurrent setup requests
        // cannot create multiple first administrators.
        adminBootstrapRepository.saveAndFlush(new AdminBootstrapMarker(INITIAL_ADMIN_MARKER));
        user.setUserName(user.getUserName().trim().toLowerCase(Locale.ROOT));
        user.setEmail(user.getEmail().trim());
        user.setPassword(passwordEncoder.encode(user.getPassword()));
        user.setRoles(List.of(Role.ADMIN));
        return userRepository.saveAndFlush(user);
    }

    private boolean hasStrongAdminBootstrapToken() {
        return adminBootstrapToken != null && adminBootstrapToken.length() >= 32;
    }

    @Override
    public boolean deleteUserById(Long id) {
        logger.info("Attempting to delete user with ID: {}", id);
        Optional<User> user = userRepository.findById(id);
        if (user.isPresent()) {
            userRepository.deleteById(id);
            logger.info("User deleted successfully with ID: {}", id);
            return true;
        }
        logger.warn("User not found with ID: {}", id);
        throw new UserNotFoundException("User not found with ID: " + id);
    }

    @Override
    @SuppressWarnings("unchecked")
    public String updateUser(Long id, Map<String, Object> updates) {
        logger.info("Received request to update user with ID: {}", id);

        Optional<User> optionalUser = userRepository.findById(id);
        if (!optionalUser.isPresent()) {
            logger.warn("User with ID {} not found.", id);
            return "User not found";
        }

        User userInDb = optionalUser.get();
        logger.info("Current user details: {}", userInDb);

        updates.forEach((key, value) -> {
            switch (key) {
                case "userName":
                    String updatedUserName = ((String) value).trim().toLowerCase(Locale.ROOT);
                    if (updatedUserName.isBlank()) {
                        throw new IllegalArgumentException("Username must not be blank");
                    }
                    if (!updatedUserName.equalsIgnoreCase(userInDb.getUserName())
                            && userRepository.existsByUserNameIgnoreCaseAndIdNot(updatedUserName, id)) {
                        throw new IllegalArgumentException("Username is already taken");
                    }
                    logger.info("Updating userName from {} to {}", userInDb.getUserName(), updatedUserName);
                    userInDb.setUserName(updatedUserName);
                    break;
                case "email":
                    logger.info("Updating email from {} to {}", userInDb.getEmail(), value);
                    userInDb.setEmail((String) value);
                    break;
                case "phoneNumber":
                    String phoneNumber = value == null ? null : value.toString().trim();
                    if (phoneNumber != null && !phoneNumber.isBlank()
                            && !phoneNumber.matches("\\+[1-9]\\d{7,14}")) {
                        throw new IllegalArgumentException("Use a mobile number in international format");
                    }
                    phoneNumber = phoneNumber == null || phoneNumber.isBlank() ? null : phoneNumber;
                    if (!java.util.Objects.equals(phoneNumber, userInDb.getPhoneNumber())) {
                        userInDb.setPhoneNumber(phoneNumber);
                        userInDb.setPhoneVerified(false);
                        phoneVerificationChallengeRepository.deleteById(userInDb.getUserName());
                        loginVerificationChallengeRepository.deleteByUserName(userInDb.getUserName());
                    }
                    break;
                case "password":
                    logger.info("Updating password for user {}", userInDb.getUserName());
                    userInDb.setPassword(passwordEncoder.encode((String) value));
                    break;
                case "roles":
                    if (value instanceof List) {
                        List<Role> updatedRoles = new ArrayList<>();
                        for (Object roleValue : (List<?>) value) {
                            if (roleValue instanceof String roleString) {
                                updatedRoles.add(Role.valueOf(roleString.toUpperCase()));
                            } else if (roleValue instanceof Role) {
                                updatedRoles.add((Role) roleValue);
                            }
                        }
                        logger.info("Updating roles from {} to {}", userInDb.getRoles(), updatedRoles);
                        userInDb.setRoles(updatedRoles);
                    }
                    break;
                default:
                    logger.warn("Invalid field: {} provided in the update request.", key);
                    throw new IllegalArgumentException("Invalid field: " + key);
            }
        });

        userRepository.save(userInDb);
        logger.info("User with ID {} updated successfully", id);
        return "User updated successfully";
    }

    @Override
    public boolean changePassword(String userName, String currentPassword, String newPassword) {
        if (currentPassword == null || currentPassword.isBlank()
                || newPassword == null || newPassword.length() < 8) {
            throw new IllegalArgumentException("A valid current password and a 8-character new password are required");
        }
        User user = userRepository.findByUserNameIgnoreCase(userName)
                .orElseThrow(() -> new UserNotFoundException("User not found"));
        if (!passwordEncoder.matches(currentPassword, user.getPassword())) {
            throw new IllegalArgumentException("The current password is incorrect");
        }
        user.setPassword(passwordEncoder.encode(newPassword));
        userRepository.save(user);
        return true;
    }
}
