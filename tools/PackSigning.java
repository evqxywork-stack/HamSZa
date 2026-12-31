import dev.modguard.DetectionPack;
import java.io.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.*;

/** Developer-only local signing tool. Never ship private key or password files. */
public final class PackSigning {
    public static void main(String[] args) throws Exception {
        if (args.length == 3 && "public".equals(args[0])) {
            KeyStore store = load(args[1], args[2]);
            System.out.println(Base64.getEncoder().encodeToString(store.getCertificate("detectionpack").getPublicKey().getEncoded()));
            return;
        }
        if (args.length == 5 && "sign".equals(args[0])) {
            if (Files.size(Paths.get(args[3])) >= DetectionPack.MAX_BYTES)
                throw new IOException("Unsigned pack exceeds limit");
            byte[] unsigned = Files.readAllBytes(Paths.get(args[3]));
            if (unsigned.length == 0 || unsigned[unsigned.length - 1] != '\n')
                throw new IOException("Unsigned pack must end in LF");
            KeyStore store = load(args[1], args[2]);
            char[] password = password(args[2]);
            Signature signer = Signature.getInstance("SHA256withRSA");
            try {
                signer.initSign((PrivateKey) store.getKey("detectionpack", password));
            } finally { Arrays.fill(password, '\0'); }
            signer.update(unsigned);
            String sigLine = "signature=" + Base64.getEncoder().encodeToString(signer.sign()) + "\n";
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            out.write(unsigned);
            out.write(sigLine.getBytes(StandardCharsets.US_ASCII));
            byte[] signed = out.toByteArray();
            DetectionPack parsed = DetectionPack.parseAndVerify(signed, store.getCertificate("detectionpack").getPublicKey(), 1);
            Files.write(Paths.get(args[4]), signed, StandardOpenOption.CREATE_NEW);
            System.out.println("Signed revision " + parsed.revision + ", entries " + parsed.entries.size());
            return;
        }
        if (args.length == 2 && "verify".equals(args[0])) {
            if (Files.size(Paths.get(args[1])) > DetectionPack.MAX_BYTES) throw new IOException("Pack too large");
            DetectionPack parsed = DetectionPack.load(Files.readAllBytes(Paths.get(args[1])), 1);
            System.out.println("Trusted revision " + parsed.revision + ", entries " + parsed.entries.size());
            return;
        }
        throw new IllegalArgumentException("Usage: public KEYSTORE PASSWORD_FILE | sign KEYSTORE PASSWORD_FILE UNSIGNED OUTPUT | verify PACK");
    }

    private static char[] password(String file) throws IOException {
        byte[] encoded = Files.readAllBytes(Paths.get(file));
        try {
            int length = encoded.length;
            while (length > 0 && (encoded[length-1] == 10 || encoded[length-1] == 13)) length--;
            char[] pass = new char[length];
            for (int i = 0; i < length; i++) pass[i] = (char)(encoded[i] & 255);
            return pass;
        } finally { Arrays.fill(encoded, (byte)0); }
    }

    private static KeyStore load(String key, String passwordFile) throws Exception {
        KeyStore store = KeyStore.getInstance("PKCS12");
        char[] pass = password(passwordFile);
        try (InputStream in = Files.newInputStream(Paths.get(key))) { store.load(in, pass); }
        finally { Arrays.fill(pass, '\0'); }
        return store;
    }
}
