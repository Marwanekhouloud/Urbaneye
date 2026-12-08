package ma.urbaneye.identity.common.exception;

public class InvalidRefreshTokenException
        extends BusinessException {

    public InvalidRefreshTokenException() {
        super("Invalid or expired refresh token");
    }
}