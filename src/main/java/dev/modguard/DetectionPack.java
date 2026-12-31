package dev.modguard;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.X509EncodedKeySpec;
import java.util.*;

/** Strictly bounded declarative pack. A successful parse always authenticates every byte. */
public final class DetectionPack {
    public static final int MAX_BYTES = 262144;
    public static final int MAX_ENTRIES = 1024;
    public static final int BUILTIN_REVISION = 1;
    public final int revision;
    public final String source;
    public final List<Entry> entries;
    private final Map<String, Entry> byHash;

    public enum Kind { CLIENT, CLEAN }
    public static final class Entry {
        public final Kind kind;
        public final String sha256, family, name, provenance;
        private Entry(Kind kind, String sha256, String family, String name, String provenance) {
            this.kind = kind;
            this.sha256 = sha256;
            this.family = family;
            this.name = name;
            this.provenance = provenance;
        }
    }

    private DetectionPack(int revision, String source, List<Entry> entries) {
        this.revision = revision;
        this.source = source;
        this.entries = Collections.unmodifiableList(new ArrayList<>(entries));
        Map<String, Entry> map = new HashMap<>();
        for (Entry entry : entries) map.put(entry.sha256, entry);
        this.byHash = Collections.unmodifiableMap(map);
    }

    public Entry lookup(String sha256) {
        return sha256 == null ? null : byHash.get(sha256.toLowerCase(Locale.ROOT));
    }

    public static PublicKey trustedKey() throws GeneralSecurityException {
        return KeyFactory.getInstance("RSA").generatePublic(
            new X509EncodedKeySpec(Base64.getDecoder().decode(PackTrust.PUBLIC_KEY)));
    }

    public static DetectionPack load(byte[] bytes, int minRevision)
            throws IOException, GeneralSecurityException {
        return parseAndVerify(bytes, trustedKey(), minRevision);
    }

    public static DetectionPack builtin() throws IOException, GeneralSecurityException {
        return load(Base64.getDecoder().decode(PackTrust.BUILTIN), BUILTIN_REVISION);
    }

    public static DetectionPack parseAndVerify(byte[] bytes, PublicKey key, int minRevision)
            throws IOException, GeneralSecurityException {
        if (bytes == null || bytes.length == 0 || bytes.length > MAX_BYTES)
            throw invalid("Pack size outside permitted bounds");
        if (!(key instanceof RSAPublicKey) || ((RSAPublicKey) key).getModulus().bitLength() < 2048
                || ((RSAPublicKey) key).getModulus().bitLength() > 4096)
            throw new GeneralSecurityException("Unsupported verification key");
        if (minRevision < 1) throw invalid("Invalid revision floor");
        // Take a defensive copy to avoid concurrent input modification between validation and verification.
        byte[] raw = bytes.clone();
        for (byte b : raw) {
            if (b != 10 && b != 9 && (b < 32 || b > 126))
                throw invalid("Only canonical ASCII pack data is permitted");
        }
        String text = new String(raw, StandardCharsets.US_ASCII);
        String[] lines = text.split("\n", -1);
        if (lines.length < 6 || lines.length > MAX_ENTRIES + 5 || !lines[lines.length - 1].isEmpty())
            throw invalid("Invalid pack line count or terminator");
        if (!"MODGUARD-DETECTION-PACK 1".equals(lines[0])) throw invalid("Unsupported pack format");
        if (!lines[1].matches("revision=[1-9][0-9]{0,8}")) throw invalid("Invalid revision");
        int revision = Integer.parseInt(lines[1].substring(9));
        if (revision < minRevision) throw invalid("Pack revision is below the accepted floor");
        if (!lines[2].startsWith("source=")) throw invalid("Missing source");
        String source = lines[2].substring(7);
        field(source, 160, "source");
        String signatureLine = lines[lines.length - 2];
        if (!signatureLine.startsWith("signature=")) throw invalid("Missing signature");
        String encodedSig = signatureLine.substring(10);
        byte[] sig;
        try {
            sig = Base64.getDecoder().decode(encodedSig);
        } catch (IllegalArgumentException ex) {
            throw invalid("Malformed signature");
        }
        int keySize = (((RSAPublicKey) key).getModulus().bitLength() + 7) / 8;
        if (sig.length != keySize || !Base64.getEncoder().encodeToString(sig).equals(encodedSig))
            throw invalid("Noncanonical signature");
        Signature verifier = Signature.getInstance("SHA256withRSA");
        verifier.initVerify(key);
        verifier.update(raw, 0, raw.length - signatureLine.length() - 1);
        if (!verifier.verify(sig)) throw new GeneralSecurityException("Pack signature is not trusted");
        List<Entry> entries = new ArrayList<>();
        String previous = "";
        for (int i = 3; i < lines.length - 2; i++) {
            if (!lines[i].startsWith("entry=")) throw invalid("Unknown entry line");
            String[] parts = lines[i].substring(6).split("\t", -1);
            if (parts.length != 5) throw invalid("Invalid entry fields");
            Kind kind;
            try {
                kind = Kind.valueOf(parts[0]);
            } catch (IllegalArgumentException ex) {
                throw invalid("Unknown entry type");
            }
            String hash = parts[1];
            if (!hash.matches("[0-9a-f]{64}")) throw invalid("Malformed SHA-256");
            if (hash.compareTo(previous) <= 0) throw invalid("Duplicate or unordered SHA-256");
            previous = hash;
            field(parts[2], 64, "family");
            field(parts[3], 128, "name");
            field(parts[4], 192, "provenance");
            entries.add(new Entry(kind, hash, parts[2], parts[3], parts[4]));
        }
        if (entries.isEmpty()) throw invalid("Empty pack");
        return new DetectionPack(revision, source, entries);
    }

    private static void field(String value, int maxLength, String label) throws IOException {
        if (value.isEmpty() || value.length() > maxLength || !value.equals(value.trim()))
            throw invalid("Invalid " + label);
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c < 32 || c > 126) throw invalid("Invalid " + label);
        }
    }

    private static IOException invalid(String message) { return new IOException(message); }
}
