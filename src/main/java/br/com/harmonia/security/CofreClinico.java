package br.com.harmonia.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;

@Service
public class CofreClinico {

    private static final String AES = "AES";
    private static final String GCM = "AES/GCM/NoPadding";
    private static final int IV = 12;
    private static final int TAG = 128;
    private final SecretKeySpec chave;
    private final byte[] hmacKey;
    private final SecureRandom random = new SecureRandom();

    public CofreClinico(@Value("${harmonia.master-key}") String masterKeyB64) {
        byte[] raw = decodificarChave(masterKeyB64);
        this.chave = new SecretKeySpec(raw, AES);
        this.hmacKey = MessageDigest.isEqual(raw, raw) ? derivarHmac(raw) : new byte[32];
    }

    private static byte[] decodificarChave(String masterKeyB64) {
        if (masterKeyB64 == null || masterKeyB64.isBlank()) {
            throw new IllegalStateException("Chave mestra ausente.");
        }
        byte[] raw;
        try {
            raw = Base64.getDecoder().decode(masterKeyB64.trim());
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException("Chave mestra inválida.");
        }
        if (raw.length != 32) {
            throw new IllegalStateException("Chave mestra inválida.");
        }
        return raw;
    }

    private static byte[] derivarHmac(byte[] raw) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(("hmac|" + Base64.getEncoder().encodeToString(raw)).getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Cofre indisponível.");
        }
    }

    public String cifrar(String texto) {
        if (texto == null || texto.isBlank()) {
            return null;
        }
        try {
            byte[] iv = new byte[IV];
            random.nextBytes(iv);
            Cipher c = Cipher.getInstance(GCM);
            c.init(Cipher.ENCRYPT_MODE, chave, new GCMParameterSpec(TAG, iv));
            byte[] ct = c.doFinal(texto.getBytes(StandardCharsets.UTF_8));
            ByteBuffer buf = ByteBuffer.allocate(iv.length + ct.length);
            buf.put(iv);
            buf.put(ct);
            return Base64.getEncoder().encodeToString(buf.array());
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Falha de proteção de dados.");
        }
    }

    public String decifrar(String blob) {
        if (blob == null || blob.isBlank()) {
            return "";
        }
        try {
            byte[] all = Base64.getDecoder().decode(blob);
            if (all.length < IV + 16) {
                return "";
            }
            ByteBuffer buf = ByteBuffer.wrap(all);
            byte[] iv = new byte[IV];
            buf.get(iv);
            byte[] ct = new byte[buf.remaining()];
            buf.get(ct);
            Cipher c = Cipher.getInstance(GCM);
            c.init(Cipher.DECRYPT_MODE, chave, new GCMParameterSpec(TAG, iv));
            return new String(c.doFinal(ct), StandardCharsets.UTF_8);
        } catch (Exception e) {
            return "";
        }
    }

    public byte[] cifrarBytes(byte[] dados) {
        if (dados == null || dados.length == 0) {
            throw new IllegalArgumentException("Arquivo vazio.");
        }
        try {
            byte[] iv = new byte[IV];
            random.nextBytes(iv);
            Cipher c = Cipher.getInstance(GCM);
            c.init(Cipher.ENCRYPT_MODE, chave, new GCMParameterSpec(TAG, iv));
            byte[] ct = c.doFinal(dados);
            ByteBuffer buf = ByteBuffer.allocate(iv.length + ct.length);
            buf.put(iv);
            buf.put(ct);
            return buf.array();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Falha de proteção de dados.");
        }
    }

    public byte[] decifrarBytes(byte[] blob) {
        if (blob == null || blob.length < IV + 16) {
            return new byte[0];
        }
        try {
            ByteBuffer buf = ByteBuffer.wrap(blob);
            byte[] iv = new byte[IV];
            buf.get(iv);
            byte[] ct = new byte[buf.remaining()];
            buf.get(ct);
            Cipher c = Cipher.getInstance(GCM);
            c.init(Cipher.DECRYPT_MODE, chave, new GCMParameterSpec(TAG, iv));
            return c.doFinal(ct);
        } catch (Exception e) {
            return new byte[0];
        }
    }

    public String hmacCpf(String cpf) {
        String n = somenteDigitos(cpf);
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(hmacKey, "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(n.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Falha de proteção de dados.");
        }
    }

    public static String somenteDigitos(String v) {
        if (v == null) {
            return "";
        }
        return v.replaceAll("\\D", "");
    }

    public static String mascararCpf(String cpf) {
        String d = somenteDigitos(cpf);
        if (d.length() != 11) {
            return "***.***.***-**";
        }
        return "***.***." + d.substring(6, 9) + "-" + d.substring(9);
    }

    public static String formatarCpf(String cpf) {
        String d = somenteDigitos(cpf);
        if (d.length() != 11) {
            return d;
        }
        return d.substring(0, 3) + "." + d.substring(3, 6) + "." + d.substring(6, 9) + "-" + d.substring(9);
    }
}
