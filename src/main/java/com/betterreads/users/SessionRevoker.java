package com.betterreads.users;

import java.util.UUID;

import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

public interface SessionRevoker extends Repository<User, Long> {

    @Modifying
    @Query(value = """
        UPDATE refresh_token SET revoked_at = CURRENT_TIMESTAMP WHERE user_id = :userId AND revoked_at IS NULL
        """, nativeQuery = true)
    void revokeAllInCurrentTransaction(@Param("userId") long userId);

    @Modifying
    @Query(value = """
        UPDATE refresh_token SET revoked_at = CURRENT_TIMESTAMP
        WHERE user_id = :userId AND revoked_at IS NULL AND session_id <> :sessionId
        """, nativeQuery = true)
    void revokeOthersInCurrentTransaction(@Param("userId") long userId, @Param("sessionId") UUID sessionId);
}
