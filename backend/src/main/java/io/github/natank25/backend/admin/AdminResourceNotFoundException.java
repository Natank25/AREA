package io.github.natank25.backend.admin;

/** An administrative resource does not exist. */
public class AdminResourceNotFoundException extends RuntimeException {

    public AdminResourceNotFoundException(String resourceType, String resourceId) {
        super(resourceType + " " + resourceId + " not found");
    }
}
