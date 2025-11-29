import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;

public class pinhash {
    public static void main(String[] args) {
        String plainPin = "1234"; // This is the PIN you want to use
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] hash = md.digest(plainPin.getBytes());
            String hashedPin = Base64.getEncoder().encodeToString(hash);
            System.out.println("Plain PIN: " + plainPin);
            System.out.println("Hashed PIN: " + hashedPin);
        } catch (NoSuchAlgorithmException e) {
            e.printStackTrace();
        }
    }
}