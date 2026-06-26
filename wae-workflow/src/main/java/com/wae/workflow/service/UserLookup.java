package com.wae.workflow.service;

/**
 * Interface for looking up user IDs without depending on wae-auth module.
 */
public interface UserLookup {
    Long getUserIdByEmail(String email);
}
