import com.android.apksig.ApkVerifier;
import java.io.File;
import java.security.MessageDigest;
import java.util.HexFormat;

/** Run with the Android SDK's lib/apksigner.jar on the classpath and JDK 17. */
public final class VerifyRelease {
    // Production certificate on the publicly distributed v3.0.0 and v3.0.1 APKs.
    private static final String PRODUCTION =
        "9dc4f5de70debcc1e0e897dd521361553688af427da7953bf0566834a3fcdd12";

    public static void main(String[] args) throws Exception {
        if (args.length != 1) throw new IllegalArgumentException("Expected one release APK");
        var result = new ApkVerifier.Builder(new File(args[0])).build().verify();
        if (!result.isVerified()) {
            throw new SecurityException("APK signature verification failed: " + result.getAllErrors());
        }
        var signers = result.getSignerCertificates();
        if (signers.size() != 1) {
            throw new SecurityException("Expected one APK signer, found " + signers.size());
        }
        byte[] certificate = signers.get(0).getEncoded();
        String actual = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(certificate));
        System.out.println("Verified APK certificate SHA-256: " + actual);
        if (!PRODUCTION.equals(actual)) {
            throw new SecurityException("APK signer differs from the installed production release");
        }
    }
}
