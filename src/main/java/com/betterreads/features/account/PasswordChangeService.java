package com.betterreads.features.account;

import com.betterreads.crypto.PasswordByteLimit;
import com.betterreads.errors.InvalidRequestException;
import com.betterreads.users.SessionRevoker;
import com.betterreads.users.User;
import com.betterreads.users.UserLookup;
import com.betterreads.users.UserPasswords;

import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class PasswordChangeService {

    private static final Logger LOG = LoggerFactory.getLogger(PasswordChangeService.class);

    private static final String WRONG_CURRENT_PASSWORD = "Current password is incorrect";

    private static final String SAME_PASSWORD = "New password must differ from the current password";

    private final EmailTokenIssuer tokenIssuer;

    private final UserLookup userLookup;

    private final UserPasswords userPasswords;

    private final SessionRevoker sessionRevoker;

    PasswordChangeService(
        final EmailTokenIssuer tokenIssuer,
        final UserLookup userLookup,
        final UserPasswords userPasswords,
        final SessionRevoker sessionRevoker
    ) {
        this.tokenIssuer = tokenIssuer;
        this.userLookup = userLookup;
        this.userPasswords = userPasswords;
        this.sessionRevoker = sessionRevoker;
    }

    @Transactional
    public void changePassword(
        final long userId,
        final ChangePasswordRequest request,
        final UUID sessionId
    ) {
        final User user = userLookup.requireLocked(userId);
        if (!userPasswords.matches(user, request.currentPassword())) {
            LOG.warn("Password change rejected: wrong current password userId={}", userId);
            throw new InvalidRequestException(WRONG_CURRENT_PASSWORD);
        }
        final String newPassword = request.newPassword();
        PasswordByteLimit.check(newPassword);
        if (userPasswords.matches(user, newPassword)) {
            LOG.warn("Password change rejected: new password equals current password userId={}", userId);
            throw new InvalidRequestException(SAME_PASSWORD);
        }
        userPasswords.setPassword(user, newPassword);
        tokenIssuer.consumeOutstanding(userId, EmailToken.Purpose.PASSWORD_RESET);
        sessionRevoker.revokeOthersInCurrentTransaction(userId, sessionId);
        LOG.info("Password changed, other refresh tokens revoked userId={}", userId);
    }
}
