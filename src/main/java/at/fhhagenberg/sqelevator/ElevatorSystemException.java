package at.fhhagenberg.sqelevator;

/**
 * Unchecked exception raised when communication with the elevator system fails
 * or no consistent snapshot could be obtained.
 */
public class ElevatorSystemException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public ElevatorSystemException(String message) {
        super(message);
    }

    public ElevatorSystemException(String message, Throwable cause) {
        super(message, cause);
    }
}
