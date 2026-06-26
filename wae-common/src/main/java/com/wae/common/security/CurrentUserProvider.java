package com.wae.common.security;

/**
 * Interface to decouple modules from Spring Security / auth module.
 * Provides the current authenticated user's email.
 */
public interface CurrentUserProvider {
    String getCurrentUserEmail();
}
