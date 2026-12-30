package com.betterreads.users;

import java.util.UUID;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

@FunctionalInterface
public interface AccessTokenCheck extends Repository<User, Long> {

    @Query(value = """
        SELECT EXISTS (SELECT 1 FROM app_user u JOIN refresh_token r ON r.user_id = u.user_id
            WHERE u.user_id = :userId AND u.deleted_at IS NULL AND u.credential_version = :credentialVersion
            AND r.session_id = :sessionId AND r.revoked_at IS NULL AND r.replaced_by IS NULL
            AND r.expires_at > CURRENT_TIMESTAMP)
        """, nativeQuery = true)
    boolean isCurrent(
        @Param("userId") long userId,
        @Param("credentialVersion") int credentialVersion,
        @Param("sessionId") UUID sessionId
    );
}
