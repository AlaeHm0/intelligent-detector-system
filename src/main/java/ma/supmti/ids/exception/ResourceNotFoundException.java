package ma.supmti.ids.exception;

/** Thrown when a requested entity (e.g. a room) does not exist. Maps to HTTP 404. */
public class ResourceNotFoundException extends RuntimeException {

    public ResourceNotFoundException(String message) {
        super(message);
    }

    public static ResourceNotFoundException room(String code) {
        return new ResourceNotFoundException("Room not found: " + code);
    }
}
