package dev.modguard;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.*;
import java.util.*;

public final class DetectionPackTest {
    private static int checked;
    private static final String A = "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa";
    private static final String B = "bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb";
    private static final String BASE = "MODGUARD-DETECTION-PACK 1\nrevision=8\nsource=Reference author\n";
    private static final String ENTRY = "entry=CLIENT\t" + A + "\tExample\tReference sample\tLocal verification\n";
    private static final String CLEAN = "entry=CLEAN\t" + B + "\tBenign\tControl mod\tPublisher checked\n";
    interface Action { void run() throws Exception; }
    private static void check(boolean b) {
        checked++;
        if (!b) throw new AssertionError("Check " + checked);
    }
    private static void rejects(Action action) throws Exception {
        checked++;
        try { action.run(); }
        catch (IOException | GeneralSecurityException expected) { return; }
        throw new AssertionError("Check " + checked + " accepted invalid data");
    }
    private static byte[] signed(String p, KeyPair k) throws Exception {
        Signature signature = Signature.getInstance("SHA256withRSA");
        signature.initSign(k.getPrivate());
        signature.update(p.getBytes(StandardCharsets.US_ASCII));
        String sign = "signature=" + Base64.getEncoder().encodeToString(signature.sign()) + "\n";
        return (p + sign).getBytes(StandardCharsets.US_ASCII);
    }
    private static void invalidSigned(String p, KeyPair k) throws Exception {
        rejects(() -> DetectionPack.parseAndVerify(signed(p,k), k.getPublic(), 1));
    }

    public static void main(String[] args) throws Exception {
        DetectionPack builtin = DetectionPack.builtin();
        check(builtin.revision == 1 && builtin.entries.size() == 7);
        check("Doomsday".equals(builtin.lookup("ea0a1bc408bb50f38975a07004661438f0dbc1f52a0845549174b8b87d106aa4").family));
        check(builtin.lookup(null) == null && builtin.lookup(A) == null);
        byte[] fixture = Files.readAllBytes(Paths.get("packs/hamsza-2.mgpack"));
        check(DetectionPack.load(fixture, 2).entries.size() == 11);
        rejects(() -> DetectionPack.load(fixture, 3));
        byte[] corrupt = fixture.clone();
        corrupt[70] ^= 1;
        rejects(() -> DetectionPack.load(corrupt, 1));
        rejects(() -> DetectionPack.load(Arrays.copyOf(fixture, fixture.length-1), 1));
        rejects(() -> DetectionPack.load(new byte[DetectionPack.MAX_BYTES + 1], 1));
        rejects(() -> DetectionPack.load(fixture, 0));
        rejects(() -> DetectionPack.load(null, 1));
        rejects(() -> DetectionPack.load(new byte[0], 1));
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        KeyPair key = generator.generateKeyPair();
        byte[] valid = signed(BASE + ENTRY + CLEAN, key);
        DetectionPack pack = DetectionPack.parseAndVerify(valid, key.getPublic(), 8);
        check(pack.revision == 8 && pack.entries.size() == 2 && pack.lookup(A.toUpperCase(Locale.ROOT)).kind == DetectionPack.Kind.CLIENT);
        check(pack.lookup(B).kind == DetectionPack.Kind.CLEAN && "Publisher checked".equals(pack.lookup(B).provenance));
        check(pack.source.equals("Reference author"));
        checked++;
        try { pack.entries.clear(); throw new AssertionError("Mutable entries"); }
        catch (UnsupportedOperationException expected) {}
        rejects(() -> DetectionPack.load(valid, 1));
        rejects(() -> DetectionPack.parseAndVerify(valid, key.getPublic(), 9));
        rejects(() -> DetectionPack.parseAndVerify(fixture, key.getPublic(), 1));
        invalidSigned(BASE + ENTRY + ENTRY, key);
        invalidSigned(BASE + CLEAN + ENTRY, key);
        invalidSigned(BASE + ENTRY.replace(A, "AB"), key);
        invalidSigned(BASE + ENTRY.replace(A, A.toUpperCase(Locale.ROOT)), key);
        invalidSigned(BASE + ENTRY.replace("CLIENT", "EXEC"), key);
        invalidSigned(BASE + ENTRY.replace("Reference sample", " Reference sample"), key);
        invalidSigned(BASE + ENTRY.replace("Example", ""), key);
        invalidSigned(BASE + ENTRY.replace("Example", String.join("", Collections.nCopies(65, "x"))), key);
        invalidSigned(BASE + ENTRY.replace("Example", "Example\tExtra"), key);
        invalidSigned(BASE + ENTRY + "run=untrusted\n", key);
        invalidSigned(BASE + ENTRY + "\n", key);
        invalidSigned(BASE, key);
        invalidSigned(BASE.replace("PACK 1", "PACK 2") + ENTRY, key);
        invalidSigned(BASE.replace("revision=8", "revision=01") + ENTRY, key);
        invalidSigned(BASE.replace("revision=8", "revision=9999999999") + ENTRY, key);
        invalidSigned(BASE.replace("revision=8", "revision=-1") + ENTRY, key);
        invalidSigned(BASE.replace("source=", "url=") + ENTRY, key);
        invalidSigned((BASE + ENTRY).replace("\n", "\r\n"), key);
        invalidSigned(BASE.replace("Reference author", "Reference\tAuthor") + ENTRY, key);
        invalidSigned(BASE + ENTRY.replace("Example", "Exam\u0000ple"), key);
        byte[] trailing = Arrays.copyOf(valid, valid.length+1);
        trailing[valid.length] = 10;
        rejects(() -> DetectionPack.parseAndVerify(trailing, key.getPublic(), 1));
        String invalidSignature = new String(valid, StandardCharsets.US_ASCII).replace("signature=", "signature=!");
        rejects(() -> DetectionPack.parseAndVerify(invalidSignature.getBytes(StandardCharsets.US_ASCII), key.getPublic(), 1));
        System.out.println("DetectionPackTest: " + checked + " checks passed");
    }
}
