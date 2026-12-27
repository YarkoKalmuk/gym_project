package com.epam.gym.service;

import com.epam.gym.model.Role;
import com.epam.gym.model.UserAccount;
import com.epam.gym.repository.UserAccountRepository;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AccountUserDetailsServiceTest {
    private final UserAccountRepository accounts = mock(UserAccountRepository.class);
    private final AccountUserDetailsService service = new AccountUserDetailsService(accounts);

    @Test
    void mapsAccountToUserDetailsWithRoleAuthority() {
        when(accounts.findAccount("coach")).thenReturn(
                Optional.of(new UserAccount("coach", "hash", Role.TRAINER, false)));

        var details = service.loadUserByUsername("coach");

        assertEquals("coach", details.getUsername());
        assertEquals("hash", details.getPassword());
        assertEquals("ROLE_TRAINER", details.getAuthorities().iterator().next().getAuthority());
        assertTrue(details.isEnabled());
    }

    @Test
    void rejectsUnknownUsername() {
        when(accounts.findAccount("ghost")).thenReturn(Optional.empty());

        assertThrows(UsernameNotFoundException.class, () -> service.loadUserByUsername("ghost"));
    }
}
