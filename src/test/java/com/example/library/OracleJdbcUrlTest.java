package com.example.library;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class OracleJdbcUrlTest {

	@Test
	void convertsTnsAliasToWalletBackedJdbcUrl() {
		assertEquals("jdbc:oracle:thin:@librarydb_tp?TNS_ADMIN=/app/wallet",
				OracleJdbcUrl.normalize(" librarydb_tp ", null));
	}

	@Test
	void usesConfiguredTnsAdminDirectoryForAlias() {
		assertEquals("jdbc:oracle:thin:@librarydb_tp?TNS_ADMIN=/Users/me/oracle_wallets/library",
				OracleJdbcUrl.normalize("librarydb_tp", "/Users/me/oracle_wallets/library"));
	}

	@Test
	void leavesFullJdbcUrlUnchanged() {
		String jdbcUrl = "jdbc:oracle:thin:@librarydb_tp?TNS_ADMIN=/custom/wallet";

		assertEquals(jdbcUrl, OracleJdbcUrl.normalize(jdbcUrl, "/app/wallet"));
	}

	@Test
	void rejectsInvalidTnsAlias() {
		assertThrows(IllegalArgumentException.class,
				() -> OracleJdbcUrl.normalize("librarydb_tp?unexpected=true", null));
	}

}
