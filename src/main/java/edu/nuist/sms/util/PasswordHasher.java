package edu.nuist.sms.util;

import org.mindrot.jbcrypt.BCrypt;

import java.nio.CharBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.regex.Pattern;

public final class PasswordHasher {
    public static final String POLICY = "密码至少 12 个字符，UTF-8 编码最多 72 字节，且不能全为空白。";
    private static final int COST = 12;
    private static final Pattern FORMAT = Pattern.compile("\\$2[aby]\\$(0[4-9]|1[0-6])\\$[./A-Za-z0-9]{53}");
    private static final String DUMMY_HASH = BCrypt.hashpw("unused authentication probe", BCrypt.gensalt(COST));

    private PasswordHasher() {
    }

    public static boolean meetsPolicy(char[] password) {
        return validBcryptInput(password) && Character.codePointCount(password, 0, password.length) >= 12
                && !CharBuffer.wrap(password).codePoints().allMatch(Character::isWhitespace);
    }

    public static String hash(char[] password) {
        if (!meetsPolicy(password)) {
            throw new IllegalArgumentException(POLICY);
        }
        return BCrypt.hashpw(new String(password), BCrypt.gensalt(COST));
    }

    public static boolean verify(char[] password, String storedHash) {
        boolean validInput = validBcryptInput(password);
        boolean validHash = storedHash != null && FORMAT.matcher(storedHash).matches();
        // jBCrypt uses the 2a marker. Under this byte limit the corrected 2b and 2y variants are compatible.
        String probe = validHash && validInput ? "$2a" + storedHash.substring(3) : DUMMY_HASH;
        boolean matches;
        try {
            matches = BCrypt.checkpw(validInput ? new String(password) : "", probe);
        } catch (IllegalArgumentException exception) {
            BCrypt.checkpw("", DUMMY_HASH);
            return false;
        }
        return validInput && validHash && matches;
    }

    private static boolean validBcryptInput(char[] password) {
        if (password == null || password.length == 0 || password.length > 72) {
            return false;
        }
        for (char character : password) {
            if (character == 0) {
                return false;
            }
        }
        CharBuffer text = CharBuffer.wrap(password);
        if (!StandardCharsets.UTF_8.newEncoder().canEncode(text)) {
            return false;
        }
        var encoded = StandardCharsets.UTF_8.encode(text);
        int length = encoded.remaining();
        if (encoded.hasArray()) {
            Arrays.fill(encoded.array(), (byte) 0);
        }
        return length <= 72;
    }
}
