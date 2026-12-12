package cd.immo.api.exception;

import org.springframework.http.HttpStatus;

public class FileStorageException extends ApiException {

    public FileStorageException(String message) {
        super(HttpStatus.INTERNAL_SERVER_ERROR, "FILE_STORAGE_ERROR", message);
    }
}
