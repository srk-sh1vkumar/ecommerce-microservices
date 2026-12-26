package com.ecommerce.user.service;

import com.ecommerce.user.dto.AuthResponse;
import com.ecommerce.user.dto.LoginRequest;
import com.ecommerce.user.dto.UserResponseDTO;
import com.ecommerce.user.entity.User;
import jakarta.validation.Valid;

/**
 * User Service interface for better abstraction and testability.
 * Defines all user management operations.
 */
public interface IUserService {

    /**
     * Authenticates a user and generates a JWT token
     */
    AuthResponse login(@Valid LoginRequest loginRequest);

    /**
     * Registers a new user in the system
     */
    UserResponseDTO register(@Valid User user);

    /**
     * Retrieves a user by email address
     */
    UserResponseDTO getUserByEmail(String email);

    /**
     * Updates user profile information
     */
    UserResponseDTO updateUserProfile(String userId, @Valid User updateData);

    /**
     * Deletes a user account
     */
    void deleteUser(String userId);

    /**
     * Checks if a user exists by email
     */
    boolean existsByEmail(String email);

    /**
     * Initiates password reset process
     */
    void requestPasswordReset(String email);
}
