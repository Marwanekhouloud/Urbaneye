import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.SecureRandom;
import java.util.Base64;

public class GenerateRsaKeys {

    public static void main(String[] args) throws Exception {

        Path directory = Path.of("..", "secrets", "jwt");

        Files.createDirectories(directory);

        Path privatePath = directory.resolve("private.pem");
        Path publicPath = directory.resolve("public.pem");

        if (Files.exists(privatePath) || Files.exists(publicPath)) {
            throw new IllegalStateException(
                    "RSA keys already exist. Generation cancelled."
            );
        }

        KeyPairGenerator generator =
                KeyPairGenerator.getInstance("RSA");

        generator.initialize(2048, new SecureRandom());

        KeyPair keyPair = generator.generateKeyPair();

        writePem(
                privatePath,
                "PRIVATE KEY",
                keyPair.getPrivate().getEncoded()
        );

        writePem(
                publicPath,
                "PUBLIC KEY",
                keyPair.getPublic().getEncoded()
        );

        System.out.println("RSA keys generated successfully!");
        System.out.println("Private key: " + privatePath.toAbsolutePath());
        System.out.println("Public key: " + publicPath.toAbsolutePath());
    }

    private static void writePem(
            Path path,
            String type,
            byte[] encoded
    ) throws Exception {

        String base64 = Base64
                .getMimeEncoder(64, new byte[]{'\n'})
                .encodeToString(encoded);

        String pem =
                "-----BEGIN " + type + "-----\n"
                        + base64 + "\n"
                        + "-----END " + type + "-----\n";

        Files.writeString(
                path,
                pem,
                java.nio.file.StandardOpenOption.CREATE_NEW
        );
    }
}