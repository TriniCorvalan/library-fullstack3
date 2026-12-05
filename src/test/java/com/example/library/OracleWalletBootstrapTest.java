package com.example.library;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.function.Consumer;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

import software.amazon.awssdk.core.ResponseInputStream;
import software.amazon.awssdk.http.AbortableInputStream;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3ClientBuilder;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.S3Exception;
import uk.org.webcompere.systemstubs.environment.EnvironmentVariables;

class OracleWalletBootstrapTest {

	@TempDir
	Path tempDirectory;

	@Test
	void extractsWalletWithRootLevelTnsNames() throws IOException {
		Path stagingDirectory = Files.createDirectory(tempDirectory.resolve("staging"));

		OracleWalletBootstrap.extractWallet(walletArchive(Map.of(
				"tnsnames.ora", "wallet connection",
				"cwallet.sso", "wallet credential")), stagingDirectory);

		assertEquals("wallet connection", Files.readString(stagingDirectory.resolve("tnsnames.ora")));
		assertEquals("wallet credential", Files.readString(stagingDirectory.resolve("cwallet.sso")));
	}

	@Test
	void rejectsArchiveWithPathTraversal() throws IOException {
		Path stagingDirectory = Files.createDirectory(tempDirectory.resolve("staging"));
		var archive = walletArchive(Map.of(
				"tnsnames.ora", "wallet connection",
				"../escaped.txt", "outside"));

		assertThrows(IOException.class, () -> OracleWalletBootstrap.extractWallet(archive, stagingDirectory));

		assertFalse(Files.exists(tempDirectory.resolve("escaped.txt")));
	}

	@Test
	void rejectsArchiveWithoutRootLevelTnsNames() throws IOException {
		Path stagingDirectory = Files.createDirectory(tempDirectory.resolve("staging"));
		var archive = walletArchive(Map.of("nested/tnsnames.ora", "wallet connection"));

		assertThrows(IOException.class, () -> OracleWalletBootstrap.extractWallet(archive, stagingDirectory));
	}

	@Test
	void buildsS3ClientWithTheDefaultRuntimeConfiguration() {
		try (S3Client ignored = S3Client.builder().region(Region.US_EAST_1).build()) {
			assertNotNull(ignored);
		}
	}

	@Test
	void skipsLoadWhenWalletEnvIsAbsent() {
		assertDoesNotThrow(() -> cleanEnvironment().execute(OracleWalletBootstrap::loadFromEnvironment));
	}

	@Test
	void requiresBothWalletSettings() throws Exception {
		cleanEnvironment().set("ORACLE_WALLET_S3_BUCKET", "bucket").execute(() -> {
			IllegalStateException error = assertThrows(IllegalStateException.class,
					OracleWalletBootstrap::loadFromEnvironment);
			assertTrue(error.getMessage().contains("must both be configured"));
		});
	}

	@Test
	void requiresAwsRegionWhenWalletIsConfigured() throws Exception {
		cleanEnvironment().set("ORACLE_WALLET_S3_BUCKET", "bucket")
				.set("ORACLE_WALLET_S3_KEY", "wallet.zip").execute(() -> {
					IllegalStateException error = assertThrows(IllegalStateException.class,
							OracleWalletBootstrap::loadFromEnvironment);
					assertTrue(error.getMessage().contains("AWS_REGION"));
				});
	}

	@Test
	void loadsConfiguredWalletFromS3AndCopiesNestedFiles() throws Exception {
		Path wallet = tempDirectory.resolve("wallet");
		Files.createDirectories(wallet);
		Files.writeString(wallet.resolve("tnsnames.ora"), "old");
		ByteArrayInputStream archive = walletArchive(Map.of(
				"tnsnames.ora", "new connection",
				"nested/", "",
				"nested/cwallet.sso", "credential"));
		cleanEnvironment().set("ORACLE_WALLET_S3_BUCKET", "wallet-bucket")
				.set("ORACLE_WALLET_S3_KEY", "oracle/wallet.zip")
				.set("AWS_DEFAULT_REGION", "us-east-1")
				.set("TNS_ADMIN", wallet.toString()).execute(() -> withMockedS3(s3 -> {
					when(s3.getObject(any(GetObjectRequest.class))).thenReturn(
							new ResponseInputStream<>(GetObjectResponse.builder().build(),
									AbortableInputStream.create(archive)));

					OracleWalletBootstrap.loadFromEnvironment();

					@SuppressWarnings("unchecked")
					ArgumentCaptor<GetObjectRequest> request = ArgumentCaptor.forClass(GetObjectRequest.class);
					verify(s3).getObject(request.capture());
					assertEquals("wallet-bucket", request.getValue().bucket());
					assertEquals("oracle/wallet.zip", request.getValue().key());
					verify(s3).close();
				}));
		assertEquals("new connection", Files.readString(wallet.resolve("tnsnames.ora")));
		assertEquals("credential", Files.readString(wallet.resolve("nested/cwallet.sso")));
	}

	@Test
	void reportsS3ErrorsWhenDefaultWalletDirectoryIsUsed() throws Exception {
		cleanEnvironment().set("ORACLE_WALLET_S3_BUCKET", "bucket")
				.set("ORACLE_WALLET_S3_KEY", "wallet.zip")
				.set("AWS_REGION", "us-east-1").execute(() -> withMockedS3(s3 -> {
					S3Exception cause = mock(S3Exception.class);
					when(s3.getObject(any(GetObjectRequest.class))).thenThrow(cause);
					IllegalStateException error = assertThrows(IllegalStateException.class,
							OracleWalletBootstrap::loadFromEnvironment);
					assertEquals("Unable to load the Oracle wallet from S3.", error.getMessage());
					assertEquals(cause, error.getCause());
					verify(s3).close();
				}));
	}

	private EnvironmentVariables cleanEnvironment() {
		return new EnvironmentVariables().set("ORACLE_WALLET_S3_BUCKET", "")
				.set("ORACLE_WALLET_S3_KEY", "").set("AWS_REGION", "")
				.set("AWS_DEFAULT_REGION", "").set("TNS_ADMIN", "");
	}

	private void withMockedS3(Consumer<S3Client> test) {
		S3Client s3 = mock(S3Client.class);
		S3ClientBuilder builder = mock(S3ClientBuilder.class);
		when(builder.region(any(Region.class))).thenReturn(builder);
		when(builder.build()).thenReturn(s3);
		try (MockedStatic<S3Client> clients = mockStatic(S3Client.class)) {
			clients.when(S3Client::builder).thenReturn(builder);
			test.accept(s3);
		}
	}

	private ByteArrayInputStream walletArchive(Map<String, String> entries) throws IOException {
		ByteArrayOutputStream archive = new ByteArrayOutputStream();
		try (ZipOutputStream zip = new ZipOutputStream(archive)) {
			for (Map.Entry<String, String> entry : entries.entrySet()) {
				zip.putNextEntry(new ZipEntry(entry.getKey()));
				zip.write(entry.getValue().getBytes());
				zip.closeEntry();
			}
		}
		return new ByteArrayInputStream(archive.toByteArray());
	}

}
