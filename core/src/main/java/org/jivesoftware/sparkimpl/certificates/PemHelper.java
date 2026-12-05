package org.jivesoftware.sparkimpl.certificates;

import org.bouncycastle.openssl.PEMException;
import org.bouncycastle.openssl.jcajce.JcaPEMWriter;

import javax.xml.bind.DatatypeConverter;
import java.io.*;
import java.security.KeyFactory;
import java.security.NoSuchAlgorithmException;
import java.security.PrivateKey;
import java.security.cert.CertificateException;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.security.interfaces.RSAPrivateKey;
import java.security.spec.InvalidKeySpecException;
import java.security.spec.PKCS8EncodedKeySpec;
import java.util.ArrayList;
import java.util.List;

public class PemHelper {

    //sometimes key some delimiters might be a bit customized like "RSA PRIVATE KEY" vs "PRIVATE KEY"
    private static final String[] keyBeginDelimiters = {"-----BEGIN RSA PRIVATE KEY-----",
        "-----BEGIN PRIVATE KEY-----",
    };
    private static final String[] keyEndDelimiters = {"-----END RSA PRIVATE KEY-----",
        "-----END PRIVATE KEY-----"
    };
    private static final String[] certBeginDelimiters = {"-----BEGIN CERTIFICATE-----",
        "-----BEGIN X509 CERTIFICATE-----",
        "-----BEGIN TRUSTED CERTIFICATE-----"
    };
    private static final String[] certEndDelimiters = {"-----END CERTIFICATE-----",
        "-----END X509 CERTIFICATE-----",
        "-----END TRUSTED CERTIFICATE-----"
    };

    public static PrivateKey parseKey(byte[] certAndKey) throws PEMException, InvalidKeySpecException, NoSuchAlgorithmException {
        String beginDelimiter = knowDelimiter(certAndKey, typeOfDelimiter.KEY_BEGIN);
        String endDelimiter = knowDelimiter(certAndKey, typeOfDelimiter.KEY_END);
        byte[] keyBytes = parseDERFromPEM(certAndKey, beginDelimiter, endDelimiter);
        return generatePrivateKeyFromDER(keyBytes);
    }

    public static X509Certificate parseCertificate(byte[] certAndKey) throws PEMException, CertificateException {
        String beginDelimiter = knowDelimiter(certAndKey, typeOfDelimiter.CERT_BEGIN);
        String endDelimiter = knowDelimiter(certAndKey, typeOfDelimiter.CERT_END);
        byte[] certBytes = parseDERFromPEM(certAndKey, beginDelimiter, endDelimiter);
        return generateCertificateFromDER(certBytes);
    }

    protected static byte[] parseDERFromPEM(byte[] pem, String beginDelimiter, String endDelimiter)
        throws PEMException {
        String data = new String(pem);
        if (!data.contains(beginDelimiter) || !data.contains(endDelimiter)) {
            throw new PEMException("File doesn't contains begin delimiter: " + beginDelimiter + "or end delimiter: " + endDelimiter);
        }
        String[] tokens = data.split(beginDelimiter);
        tokens = tokens[1].split(endDelimiter);
        return DatatypeConverter.parseBase64Binary(tokens[0]);
    }

    protected static RSAPrivateKey generatePrivateKeyFromDER(byte[] keyBytes) throws InvalidKeySpecException, NoSuchAlgorithmException {
        PKCS8EncodedKeySpec spec = new PKCS8EncodedKeySpec(keyBytes);
        KeyFactory factory = KeyFactory.getInstance("RSA");
        return (RSAPrivateKey) factory.generatePrivate(spec);
    }

    /**
     * @param pem it's byte array representation of pem file
     */
    protected static String knowDelimiter(byte[] pem, typeOfDelimiter type) throws PEMException {
        if (!(type instanceof typeOfDelimiter)) {
            throw new IllegalArgumentException();
        }
        String header = new String(pem);
        String knownDelimiter = null;
        String[] deliArray = null;
        switch (type) {
            case KEY_BEGIN:
                deliArray = keyBeginDelimiters;
                break;
            case KEY_END:
                deliArray = keyEndDelimiters;
                break;
            case CERT_BEGIN:
                deliArray = certBeginDelimiters;
                break;
            case CERT_END:
                deliArray = certEndDelimiters;
                break;
        }
        for (String delimiter : deliArray) {
            if (header.contains(delimiter)) {
                knownDelimiter = delimiter;
            }
        }
        if (knownDelimiter == null) {
            throw new PEMException("Pem file doesn't include: " + type + " kind of delimiter");
        }
        return knownDelimiter;
    }

    protected static X509Certificate generateCertificateFromDER(byte[] certBytes) throws CertificateException {
        CertificateFactory factory = CertificateFactory.getInstance("X.509");
        return (X509Certificate) factory.generateCertificate(new ByteArrayInputStream(certBytes));
    }

    /**
     * Saves object to PEM file
     *
     * @param object meant to be saved
     * @param file   to which object should be saved
     */
    public static void saveToPemFile(Object object, File file) throws IOException {
        try (JcaPEMWriter pem = new JcaPEMWriter(new OutputStreamWriter(new FileOutputStream(file)))) {
            pem.writeObject(object);
        }
    }

    public enum typeOfDelimiter {
        KEY_BEGIN, KEY_END, CERT_BEGIN, CERT_END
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
            try (JcaPEMWriter pem = new JcaPEMWriter(new OutputStreamWriter(new FileOutputStream(file)))) {
                for (Object object : buildList) {
                    pem.writeObject(object);
                }
            }
        }
    }

}
