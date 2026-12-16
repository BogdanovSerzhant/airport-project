package airport.server.http;

import airport.common.dto.LoginRequest;
import airport.common.dto.RegisterRequest;
import airport.server.service.AuthService;

import java.util.Map;

public final class Routes {
    private Routes() {
    }

    public static Router build() {
        AuthService auth = new AuthService();
        Request.sessionLookup = auth::session;

        Router router = new Router();
        router.add("POST", "/api/auth/login", r -> {
            LoginRequest req = r.body(LoginRequest.class);
            return auth.login(req.username(), req.password());
        });
        router.add("POST", "/api/auth/register", r -> auth.register(r.body(RegisterRequest.class)));
        router.add("POST", "/api/auth/logout", r -> {
            r.user();
            auth.logout(r.token());
            return Map.of();
        });
        return router;
    }
}
