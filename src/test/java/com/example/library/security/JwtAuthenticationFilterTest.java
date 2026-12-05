package com.example.library.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.IOException;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import jakarta.servlet.ServletException;

@ExtendWith(MockitoExtension.class)
class JwtAuthenticationFilterTest {

	@Mock
	private JwtService jwtService;

	@InjectMocks
	private JwtAuthenticationFilter filter;

	private MockHttpServletRequest request;
	private MockHttpServletResponse response;
	private MockFilterChain filterChain;

	@BeforeEach
	void setUp() {
		request = new MockHttpServletRequest();
		response = new MockHttpServletResponse();
		filterChain = new MockFilterChain();
		SecurityContextHolder.clearContext();
	}

	@AfterEach
	void tearDown() {
		SecurityContextHolder.clearContext();
	}

	@Test
	void continuesWithoutAuthWhenHeaderIsMissing() throws ServletException, IOException {
		filter.doFilterInternal(request, response, filterChain);

		assertNull(SecurityContextHolder.getContext().getAuthentication());
		verify(jwtService, never()).isTokenValid(any());
	}

	@Test
	void continuesWithoutAuthWhenHeaderIsNotBearer() throws ServletException, IOException {
		request.addHeader("Authorization", "Basic abc");

		filter.doFilterInternal(request, response, filterChain);

		assertNull(SecurityContextHolder.getContext().getAuthentication());
		verify(jwtService, never()).isTokenValid(any());
	}

	@Test
	void setsAuthenticationWhenTokenIsValid() throws ServletException, IOException {
		request.addHeader("Authorization", "Bearer valid-token");
		when(jwtService.isTokenValid("valid-token")).thenReturn(true);
		when(jwtService.extractEmail("valid-token")).thenReturn("admin@foro.cl");
		when(jwtService.extractRol("valid-token")).thenReturn("ADMIN");

		filter.doFilterInternal(request, response, filterChain);

		Authentication auth = SecurityContextHolder.getContext().getAuthentication();
		assertEquals("admin@foro.cl", auth.getPrincipal());
		assertEquals(1, auth.getAuthorities().size());
		assertEquals("ROLE_ADMIN", auth.getAuthorities().iterator().next().getAuthority());
	}

	@Test
	void clearsContextWhenTokenProcessingFails() throws ServletException, IOException {
		request.addHeader("Authorization", "Bearer bad-token");
		when(jwtService.isTokenValid("bad-token")).thenThrow(new RuntimeException("invalid"));

		filter.doFilterInternal(request, response, filterChain);

		assertNull(SecurityContextHolder.getContext().getAuthentication());
	}

	@Test
	void doesNotOverwriteExistingAuthentication() throws ServletException, IOException {
		request.addHeader("Authorization", "Bearer valid-token");
		when(jwtService.isTokenValid("valid-token")).thenReturn(true);

		var existing = new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(
				"already@foro.cl", null, java.util.List.of());
		SecurityContextHolder.getContext().setAuthentication(existing);

		filter.doFilterInternal(request, response, filterChain);

		assertEquals("already@foro.cl", SecurityContextHolder.getContext().getAuthentication().getPrincipal());
		verify(jwtService, never()).extractEmail(any());
	}
}
