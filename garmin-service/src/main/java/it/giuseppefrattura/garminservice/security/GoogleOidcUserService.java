package it.giuseppefrattura.garminservice.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserRequest;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserService;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserService;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.stereotype.Service;

/** Restricts Google sign-in to the explicitly configured account subject. */
@Service
public class GoogleOidcUserService implements OAuth2UserService<OidcUserRequest, OidcUser> {
    private final String allowedSubject;
    private final OAuth2UserService<OidcUserRequest, OidcUser> delegate;

    @Autowired
    public GoogleOidcUserService(@Value("${security.google.allowed-subject:}") String allowedSubject) {
        this(allowedSubject, new OidcUserService());
    }

    GoogleOidcUserService(String allowedSubject, OAuth2UserService<OidcUserRequest, OidcUser> delegate) {
        this.allowedSubject = allowedSubject == null ? "" : allowedSubject.trim();
        this.delegate = delegate;
    }

    @Override
    public OidcUser loadUser(OidcUserRequest request) throws OAuth2AuthenticationException {
        if (!"google".equals(request.getClientRegistration().getRegistrationId())) {
            throw denied();
        }
        OidcUser user = delegate.loadUser(request);
        if (allowedSubject.isEmpty() || !allowedSubject.equals(user.getSubject())) {
            throw denied();
        }
        return user;
    }

    private OAuth2AuthenticationException denied() {
        return new OAuth2AuthenticationException(new OAuth2Error("access_denied"));
    }
}
