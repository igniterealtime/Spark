package org.jivesoftware.sparkimpl.certificates;

import org.bouncycastle.asn1.pkcs.EncryptedPrivateKeyInfo;
import org.bouncycastle.asn1.pkcs.PrivateKeyInfo;
import org.bouncycastle.asn1.pkcs.PKCSObjectIdentifiers;
import org.bouncycastle.asn1.pkcs.RSAPrivateKey;
import org.bouncycastle.asn1.x500.X500Name;
import org.bouncycastle.asn1.x509.AlgorithmIdentifier;
import org.bouncycastle.asn1.x509.SubjectPublicKeyInfo;
import org.bouncycastle.cert.X509CertificateHolder;
import org.bouncycastle.cert.X509v3CertificateBuilder;
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter;
import org.bouncycastle.openssl.CertificateTrustBlock;
import org.bouncycastle.openssl.PEMException;
import org.bouncycastle.openssl.X509TrustedCertificateBlock;
import org.bouncycastle.openssl.jcajce.JcaPEMWriter;
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder;
import org.bouncycastle.util.io.pem.PemObject;
import org.bouncycastle.util.io.pem.PemWriter;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.io.IOException;
import java.io.StringWriter;
import java.math.BigInteger;
import java.nio.file.Files;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.cert.X509Certificate;
import java.util.Collections;
import java.util.Date;

import static java.nio.charset.StandardCharsets.US_ASCII;
import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

/** Verifies PEM parsing and writing for private keys and X.509 certificates. */
public class PemHelperTest {
    private KeyPair rsaKeyPair;
    private X509Certificate certificate;

    @Rule
    public TemporaryFolder temporaryFolder = new TemporaryFolder();

    @Before
    public void setUp() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        rsaKeyPair = generator.generateKeyPair();
        certificate = createCertificate(rsaKeyPair, BigInteger.ONE);
    }

    @Test
    public void parsePkcs8PrivateKey() throws Exception {
        assertArrayEquals(rsaKeyPair.getPrivate().getEncoded(), PemHelper.parseIdentity(
            writeObjects(certificate, rsaKeyPair.getPrivate())
        ).getPrivateKey().getEncoded());
    }

    @Test
    public void parsePkcs1RsaPrivateKey() throws Exception {
        PrivateKeyInfo privateKeyInfo = PrivateKeyInfo.getInstance(rsaKeyPair.getPrivate().getEncoded());
        byte[] pkcs1 = RSAPrivateKey.getInstance(privateKeyInfo.parsePrivateKey()).getEncoded();
        byte[] pem = combinePem(writeObjects(certificate), writePem("RSA PRIVATE KEY", pkcs1));

        assertArrayEquals(rsaKeyPair.getPrivate().getEncoded(), PemHelper.parseIdentity(pem).getPrivateKey().getEncoded());
    }

    @Test
    public void parseEcPrivateKey() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("EC");
        generator.initialize(256);
        KeyPair ecKeyPair = generator.generateKeyPair();
        byte[] pem = combinePem(writeObjects(certificate), writePem("PRIVATE KEY", ecKeyPair.getPrivate().getEncoded()));

        assertArrayEquals(ecKeyPair.getPrivate().getEncoded(), PemHelper.parseIdentity(pem).getPrivateKey().getEncoded());
    }

    @Test
    public void parseIdentityInEitherObjectOrder() throws Exception {
        byte[] certificateThenKey = writeObjects(certificate, rsaKeyPair.getPrivate());
        byte[] keyThenCertificate = writeObjects(rsaKeyPair.getPrivate(), certificate);

        assertIdentity(PemHelper.parseIdentity(certificateThenKey));
        assertIdentity(PemHelper.parseIdentity(keyThenCertificate));
    }

    @Test
    public void parseX509AndTrustedCertificateLabels() throws Exception {
        byte[] x509Certificate = writePem("X509 CERTIFICATE", certificate.getEncoded());
        X509CertificateHolder holder = new X509CertificateHolder(certificate.getEncoded());
        X509TrustedCertificateBlock trusted = new X509TrustedCertificateBlock(
            holder,
            new CertificateTrustBlock(Collections.emptySet())
        );
        byte[] trustedCertificate = writePem("TRUSTED CERTIFICATE", trusted.getEncoded());

        assertArrayEquals(certificate.getEncoded(), PemHelper.parseIdentity(
            combinePem(writeObjects(rsaKeyPair.getPrivate()), x509Certificate)
        ).getCertificate().getEncoded());
        assertArrayEquals(certificate.getEncoded(), PemHelper.parseIdentity(
            combinePem(writeObjects(rsaKeyPair.getPrivate()), trustedCertificate)
        ).getCertificate().getEncoded());
    }

    @Test
    public void parseFirstCertificateFromMultipleCertificates() throws Exception {
        X509Certificate secondCertificate = createCertificate(rsaKeyPair, BigInteger.TWO);
        byte[] pem = writeObjects(certificate, secondCertificate, rsaKeyPair.getPrivate());

        assertEquals(certificate.getSerialNumber(), PemHelper.parseIdentity(pem).getCertificate().getSerialNumber());
    }

    @Test
    public void rejectMissingAndMalformedObjects() throws Exception {
        assertThrows(PEMException.class, () -> PemHelper.parseIdentity(new byte[0]));
        assertThrows(PEMException.class, () -> PemHelper.parseIdentity(writeObjects(rsaKeyPair.getPrivate())));
        assertThrows(PEMException.class, () -> PemHelper.parseIdentity(combinePem(
            writeObjects(certificate),
            "-----BEGIN PRIVATE KEY-----\nnot base64!\n-----END PRIVATE KEY-----".getBytes(US_ASCII)
        )));
        assertThrows(PEMException.class, () -> PemHelper.parseIdentity(combinePem(
            writeObjects(rsaKeyPair.getPrivate()),
            writePem("CERTIFICATE", new byte[]{1, 2, 3})
        )));
    }

    @Test
    public void rejectEncryptedPrivateKey() throws Exception {
        EncryptedPrivateKeyInfo encrypted = new EncryptedPrivateKeyInfo(
            new AlgorithmIdentifier(PKCSObjectIdentifiers.id_PBES2),
            new byte[]{1, 2, 3}
        );
        byte[] pem = combinePem(
            writeObjects(certificate, rsaKeyPair.getPrivate()),
            writePem("ENCRYPTED PRIVATE KEY", encrypted.getEncoded())
        );

        assertThrows(PEMException.class, () -> PemHelper.parseIdentity(pem));
    }

    @Test
    public void saveAndReadPemFiles() throws Exception {
        File keyFile = temporaryFolder.newFile("private-key.pem");
        PemHelper.saveToPemFile(rsaKeyPair.getPrivate(), keyFile);
        assertArrayEquals(rsaKeyPair.getPrivate().getEncoded(), PemHelper.parseIdentity(
            combinePem(writeObjects(certificate), Files.readAllBytes(keyFile.toPath()))
        ).getPrivateKey().getEncoded());

        File identityFile = temporaryFolder.newFile("identity.pem");
        PemHelper.PemBuilder builder = new PemHelper.PemBuilder();
        builder.add(certificate);
        builder.add(rsaKeyPair.getPrivate());
        builder.saveToPemFile(identityFile);
        assertIdentity(PemHelper.parseIdentity(Files.readAllBytes(identityFile.toPath())));
    }

    private void assertIdentity(PemHelper.PemIdentity identity) throws Exception {
        assertArrayEquals(certificate.getEncoded(), identity.getCertificate().getEncoded());
        assertArrayEquals(rsaKeyPair.getPrivate().getEncoded(), identity.getPrivateKey().getEncoded());
    }

    private X509Certificate createCertificate(KeyPair keyPair, BigInteger serial) throws Exception {
        X500Name name = new X500Name("CN=PemHelperTest");
        Date now = new Date();
        X509v3CertificateBuilder builder = new X509v3CertificateBuilder(
            name,
            serial,
            new Date(now.getTime() - 1000),
            new Date(now.getTime() + 86400000),
            name,
            SubjectPublicKeyInfo.getInstance(keyPair.getPublic().getEncoded())
        );
        X509CertificateHolder holder = builder.build(new JcaContentSignerBuilder("SHA256withRSA").build(keyPair.getPrivate()));
        return new JcaX509CertificateConverter().getCertificate(holder);
    }

    private byte[] writeObjects(Object... objects) throws IOException {
        StringWriter output = new StringWriter();
        try (JcaPEMWriter writer = new JcaPEMWriter(output)) {
            for (Object object : objects) {
                writer.writeObject(object);
            }
        }
        return output.toString().getBytes(US_ASCII);
    }

    private byte[] writePem(String type, byte[] content) throws Exception {
        StringWriter output = new StringWriter();
        try (PemWriter writer = new PemWriter(output)) {
            writer.writeObject(new PemObject(type, content));
        }
        return output.toString().getBytes(US_ASCII);
    }

    private byte[] combinePem(byte[]... pemParts) {
        StringBuilder pem = new StringBuilder();
        for (byte[] part : pemParts) {
            pem.append(new String(part, US_ASCII));
        }
        return pem.toString().getBytes(US_ASCII);
    }
}
