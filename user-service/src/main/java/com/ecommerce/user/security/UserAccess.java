package com.ecommerce.user.security;

import com.ecommerce.common.security.AccessRules;
import com.ecommerce.user.repository.UserRepository;
import org.springframework.stereotype.Component;

/** Tells {@code @PreAuthorize} whether an account belongs to the logged-in user. */
@Component("userAccess")
public class UserAccess {

    /** For methods with a {@code userId} parameter. */
    public static final String OWNER_OR_STAFF =
            AccessRules.STAFF + " or @userAccess.isOwner(#userId, authentication.name)";

    private final UserRepository userRepository;

    public UserAccess(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    public boolean isOwner(String userId, String email) {
        return userRepository.findById(userId)
                .filter(user -> email.equalsIgnoreCase(user.getEmail()))
                .isPresent();
    }
}
