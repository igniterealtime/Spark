package org.jivesoftware.sparkimpl.certificates;

import org.bouncycastle.asn1.pkcs.PrivateKeyInfo;
import org.bouncycastle.cert.X509CertificateHolder;
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter;
import org.bouncycastle.openssl.PEMEncryptedKeyPair;
import org.bouncycastle.openssl.PEMException;
import org.bouncycastle.openssl.PEMKeyPair;
import org.bouncycastle.openssl.PEMParser;
import org.bouncycastle.openssl.X509TrustedCertificateBlock;
import org.bouncycastle.openssl.jcajce.JcaPEMKeyConverter;
import org.bouncycastle.openssl.jcajce.JcaPEMWriter;
import org.bouncycastle.pkcs.PKCS8EncryptedPrivateKeyInfo;

import java.io.*;
import java.security.PrivateKey;
import java.security.cert.CertificateException;
import java.security.cert.X509Certificate;
import java.util.ArrayList;
import java.util.List;

import static java.nio.charset.StandardCharsets.US_ASCII;

/** Parses and writes PEM-encoded private keys and certificates. */
public class PemHelper {
    static PemIdentity parseIdentity(File file) throws IOException, CertificateException {
        Reader keyReader = new FileReader(file);
        PemIdentity identity = parseIdentity(keyReader);
        return identity;
    }

    static PemIdentity parseIdentity(byte[] certAndKey)
        throws PEMException, CertificateException {
        Reader keyReader = new InputStreamReader(new ByteArrayInputStream(certAndKey), US_ASCII);
        return parseIdentity(keyReader);
    }

    private static PemIdentity parseIdentity(Reader keyReader) throws CertificateException, PEMException {
        PrivateKey privateKey = null;
        X509Certificate certificate = null;
        JcaPEMKeyConverter keyConverter = new JcaPEMKeyConverter();
        JcaX509CertificateConverter certificateConverter = new JcaX509CertificateConverter();
        try (PEMParser parser = new PEMParser(keyReader)) {
            Object object;
            while ((object = parser.readObject()) != null) {
                if (object instanceof PEMEncryptedKeyPair || object instanceof PKCS8EncryptedPrivateKeyInfo) {
                    throw new PEMException("Encrypted private keys are not supported");
                }
                if (privateKey == null) {
                    if (object instanceof PEMKeyPair) {
                        privateKey = keyConverter.getPrivateKey(((PEMKeyPair) object).getPrivateKeyInfo());
                    } else if (object instanceof PrivateKeyInfo) {
                        privateKey = keyConverter.getPrivateKey((PrivateKeyInfo) object);
                    }
                }
                if (certificate == null) {
                    if (object instanceof X509CertificateHolder) {
                        certificate = certificateConverter.getCertificate((X509CertificateHolder) object);
                    } else if (object instanceof X509TrustedCertificateBlock) {
                        X509TrustedCertificateBlock trusted = (X509TrustedCertificateBlock) object;
                        certificate = certificateConverter.getCertificate(trusted.getCertificateHolder());
                    }
                }
            }
        } catch (PEMException e) {
            throw e;
        } catch (IOException e) {
            throw new PEMException("Unable to parse PEM data", e);
        }

        if (privateKey == null) {
            throw new PEMException("PEM data does not contain a private key");
        }
        if (certificate == null) {
            throw new PEMException("PEM data does not contain a certificate");
        }
        return new PemIdentity(certificate, privateKey);
    }

    public static class PemIdentity {
        private final X509Certificate certificate;
        private final PrivateKey privateKey;

        private PemIdentity(X509Certificate certificate, PrivateKey privateKey) {
            this.certificate = certificate;
            this.privateKey = privateKey;
        }

        public X509Certificate getCertificate() {
            return certificate;
        }

        public PrivateKey getPrivateKey() {
            return privateKey;
        }
    }

    /**
     * Saves object to PEM file
     *
     * @param object meant to be saved
     * @param file   to which object should be saved
     */
    public static void saveToPemFile(Object object, File file) throws IOException {
        try (JcaPEMWriter pem = new JcaPEMWriter(new OutputStreamWriter(new FileOutputStream(file), US_ASCII))) {
            pem.writeObject(object);
        }
    }

    /**
     * This class can be used to write few object into one PEM file.
     *
     * @author Paweł Ścibiorski
     */
    public static class PemBuilder {
        private final List<Object> buildList = new ArrayList<>();

        public void add(Object object) {
            buildList.add(object);
        }

        public void saveToPemFile(File file) throws IOException {
            try (JcaPEMWriter pem = new JcaPEMWriter(new OutputStreamWriter(new FileOutputStream(file), US_ASCII))) {
                for (Object object : buildList) {
                    pem.writeObject(object);
                }
            }
        }
    }
}
