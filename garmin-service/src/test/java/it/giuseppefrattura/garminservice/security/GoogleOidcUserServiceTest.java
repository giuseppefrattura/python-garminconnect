package it.giuseppefrattura.garminservice.security;

import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserRequest;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserService;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class GoogleOidcUserServiceTest {
    @Test
    void acceptsOnlyConfiguredGoogleSubject() {
        OidcUserRequest request = mock(OidcUserRequest.class);
        ClientRegistration registration = mock(ClientRegistration.class);
        OidcUser user = mock(OidcUser.class);
        @SuppressWarnings("unchecked")
        OAuth2UserService<OidcUserRequest, OidcUser> delegate = mock(OAuth2UserService.class);
        when(request.getClientRegistration()).thenReturn(registration);
        when(registration.getRegistrationId()).thenReturn("google");
        when(delegate.loadUser(request)).thenReturn(user);
        when(user.getSubject()).thenReturn("12345");
        assertSame(user, new GoogleOidcUserService("12345", delegate).loadUser(request));
        assertThrows(OAuth2AuthenticationException.class, () -> new GoogleOidcUserService("", delegate).loadUser(request));
        assertThrows(OAuth2AuthenticationException.class, () -> new GoogleOidcUserService("999", delegate).loadUser(request));
        when(registration.getRegistrationId()).thenReturn("other");
        assertThrows(OAuth2AuthenticationException.class, () -> new GoogleOidcUserService("12345", delegate).loadUser(request));
    }
}
