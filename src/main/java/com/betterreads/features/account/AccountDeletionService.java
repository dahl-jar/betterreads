package com.betterreads.features.account;

import com.betterreads.users.SessionRevoker;
import com.betterreads.users.User;
import com.betterreads.users.UserRepository;

import java.time.Instant;
import java.util.Arrays;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class AccountDeletionService {

    private static final Logger LOG = LoggerFactory.getLogger(AccountDeletionService.class);

    private final UserRepository userRepository;

    private final SessionRevoker sessionRevoker;

    private final EmailTokenIssuer tokenIssuer;

    AccountDeletionService(
        final UserRepository userRepository,
        final SessionRevoker sessionRevoker,
        final EmailTokenIssuer tokenIssuer
    ) {
        this.userRepository = userRepository;
        this.sessionRevoker = sessionRevoker;
        this.tokenIssuer = tokenIssuer;
    }

    @Transactional
    public void deleteOwnAccount(final long userId) {
        userRepository.findByIdForUpdate(userId).ifPresentOrElse(
            this::softDelete,
            () -> LOG.info("auth.account-deletion.delete no-op userId={} reason=already-deleted-or-unknown", userId));
    }

    private void softDelete(final User user) {
        final long userId = user.getUserId();
        user.setDeletedAt(Instant.now());
        userRepository.save(user);
        Arrays.stream(EmailToken.Purpose.values())
            .forEach(purpose -> tokenIssuer.consumeOutstanding(userId, purpose));
        sessionRevoker.revokeAllInCurrentTransaction(userId);
        LOG.info("auth.account-deletion.delete soft-deleted userId={}", userId);
    }
}
