package com.betterreads.features.session;

import com.betterreads.logging.LogSanitizer;
import com.betterreads.users.EmailNormalizer;
import com.betterreads.users.User;
import com.betterreads.users.UserPasswords;
import com.betterreads.users.UserRepository;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

@Service
class SessionServiceImpl implements SessionService {

    private static final Logger LOG = LoggerFactory.getLogger(SessionServiceImpl.class);

    private final UserRepository userRepository;

    private final UserPasswords userPasswords;

    private final RegistrationWriter registrationWriter;

    SessionServiceImpl(
        final UserRepository userRepository,
        final UserPasswords userPasswords,
        final RegistrationWriter registrationWriter
    ) {
        this.userRepository = userRepository;
        this.userPasswords = userPasswords;
        this.registrationWriter = registrationWriter;
    }

    @Override
    public void register(final RegisterRequest request) {
        final String normalizedEmail = EmailNormalizer.normalize(request.email());
        registrationWriter.rejectTakenUsername(request.username());
        final boolean emailTaken = userRepository.isEmailTaken(normalizedEmail);

        final User user = new User();
        user.setUsername(request.username());
        user.setEmail(normalizedEmail);
        userPasswords.setPassword(user, request.password());

        if (emailTaken) {
            registrationWriter.notifyEmailOwner(normalizedEmail);
            return;
        }
        try {
            registrationWriter.create(user);
        } catch (final DataIntegrityViolationException ex) {
            LOG.warn("Registration insert failed on a constraint username={}",
                LogSanitizer.forLog(request.username()));
            if (!registrationWriter.resolveClash(request.username(), normalizedEmail)) {
                throw ex;
            }
        }
    }
}
