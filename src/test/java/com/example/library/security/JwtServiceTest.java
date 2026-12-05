package com.example.library.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.Date;

import javax.crypto.SecretKey;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

class JwtServiceTest {

	private static final String SECRET = "ForoJwtSecretKey2026DuocFullstackIIIExp1Semana2Segura";

	private JwtService jwtService;
	private SecretKey signingKey;

	@BeforeEach
	void setUp() {
		jwtService = new JwtService();
		ReflectionTestUtils.setField(jwtService, "secret", SECRET);
		signingKey = Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8));
	}

	@Test
	void extractEmailReturnsSubject() {
		String token = token("admin@foro.cl", "ADMIN", hoursFromNow(1));

		assertEquals("admin@foro.cl", jwtService.extractEmail(token));
	}

	@Test
	void extractRolReturnsClaim() {
		String token = token("user@foro.cl", "USER", hoursFromNow(1));

		assertEquals("USER", jwtService.extractRol(token));
	}

	@Test
	void isTokenValidReturnsTrueForFreshToken() {
		String token = token("admin@foro.cl", "ADMIN", hoursFromNow(1));

		assertTrue(jwtService.isTokenValid(token));
	}

	@Test
	void isTokenValidReturnsFalseForExpiredToken() {
		String token = token("admin@foro.cl", "ADMIN", hoursFromNow(-1));

		assertFalse(jwtService.isTokenValid(token));
	}

	@Test
	void isTokenValidReturnsFalseForMalformedToken() {
		assertFalse(jwtService.isTokenValid("not-a-jwt"));
	}

	@Test
	void isTokenValidReturnsFalseForWrongSignature() {
		SecretKey otherKey = Keys.hmacShaKeyFor(
				"OtraClaveJwtDistinta2026DuocFullstackIIISegura".getBytes(StandardCharsets.UTF_8));
		String token = Jwts.builder()
				.subject("admin@foro.cl")
				.claim("rol", "ADMIN")
				.expiration(hoursFromNow(1))
				.signWith(otherKey)
				.compact();

		assertFalse(jwtService.isTokenValid(token));
	}

	@Test
	void extractEmailThrowsForInvalidToken() {
		assertThrows(Exception.class, () -> jwtService.extractEmail("broken"));
	}

	private String token(String email, String rol, Date expiration) {
		return Jwts.builder()
				.subject(email)
				.claim("rol", rol)
				.expiration(expiration)
				.signWith(signingKey)
				.compact();
	}

	private Date hoursFromNow(int hours) {
		return new Date(System.currentTimeMillis() + hours * 3_600_000L);
	}
}
