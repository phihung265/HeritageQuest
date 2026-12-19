package vn.hq.gateway.auth;

import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

/** Gateway verifies browser sessions against the same store used to issue them. */
@Service
public class SessionVerifier {
    private final Accounts accounts;

    SessionVerifier(Accounts accounts) {
        this.accounts = accounts;
    }

    public Mono<Boolean> active(String sid, String user, String role) {
        return Mono.fromCallable(() -> accounts.active(sid, user, role))
                .subscribeOn(Schedulers.boundedElastic());
    }
}
