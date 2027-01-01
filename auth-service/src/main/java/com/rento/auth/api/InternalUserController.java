package com.rento.auth.api;

import com.rento.auth.service.IdentityService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/internal/users")
public class InternalUserController {

    private final IdentityService identityService;
    private final String coreSecret;
    private final String paymentSecret;

    public InternalUserController(
            IdentityService identityService,
            @Value("${rento.internal.core-secret:}") String coreSecret,
            @Value("${rento.internal.payment-secret:}") String paymentSecret) {
        this.identityService = identityService;
        this.coreSecret = coreSecret;
        this.paymentSecret = paymentSecret;
    }

    @GetMapping("/{id}/status")
    public AuthDtos.InternalUserStatusResponse userStatus(
            @PathVariable String id,
            @RequestHeader(value = "X-Internal-Service-Token", required = false) String token) {
        boolean allowed = StringUtils.hasText(token)
                && ((StringUtils.hasText(coreSecret) && coreSecret.equals(token))
                || (StringUtils.hasText(paymentSecret) && paymentSecret.equals(token)));
        if (!allowed) {
            throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "Invalid internal service credential");
        }
        return identityService.internalUserStatus(id);
    }
}
