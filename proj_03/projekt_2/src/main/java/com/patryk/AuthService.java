package com.patryk;

public class AuthService {
    public enum Role {
        ADMIN,
        CLIENT
    }

    public Role login(String username, String password) throws InvalidCredentialsException {

        if (username.equals("admin") && password.equals("admin123")) {
            return Role.ADMIN;
        } else if (username.equals("client") && password.equals("client123")) {
            return Role.CLIENT;
        }

        throw new InvalidCredentialsException("Invalid username or password");
    }

    public static class InvalidCredentialsException extends Exception {
        public InvalidCredentialsException(String message) {
            super(message);
        }
    }
}
