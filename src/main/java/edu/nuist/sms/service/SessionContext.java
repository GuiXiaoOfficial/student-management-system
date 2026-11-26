package edu.nuist.sms.service;

import edu.nuist.sms.entity.User;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

public final class SessionContext {
    private final AtomicReference<User> current = new AtomicReference<>();

    public Optional<User> currentUser() {
        return Optional.ofNullable(current.get());
    }

    void signIn(User user) {
        current.set(user);
    }

    void clear() {
        current.set(null);
    }

    void revoke(User user) {
        current.compareAndSet(user, null);
    }
}
