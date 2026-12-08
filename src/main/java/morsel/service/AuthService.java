package morsel.service;

import com.fasterxml.jackson.core.type.TypeReference;
import morsel.model.actors.Actor;
import morsel.model.data.UserEntry;
import morsel.model.exceptions.InvalidCredentialsException;
import morsel.model.exceptions.NoSuchUserException;
import morsel.model.exceptions.UnlikeValidationPasswordException;
import morsel.model.exceptions.UserAlreadyExistsException;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;
import java.util.HashMap;

/**
 * Handles user registration, authentication, password hashing, and profile updates.
 */
public class AuthService {

    private final IdGenerator idGenerator;
    private final StorageService<HashMap<String, UserEntry>> userStore;
    private final MessageDigest md;

    public AuthService(String dataDir, IdGenerator idGenerator) throws IOException, NoSuchAlgorithmException {
        this.idGenerator = idGenerator;
        this.md = MessageDigest.getInstance("SHA-256");
        this.userStore = new StorageService<>(
                dataDir + "/userStore.json",
                new TypeReference<>() {},
                HashMap::new
        );
        seedDefaultAdminIfEmpty();
    }

    private void seedDefaultAdminIfEmpty() throws IOException {
        if (userStore.readFrom().isEmpty()) {
            try {
                registerCredentials("admin", "admin123", "admin123", Actor.Role.ADMIN);
            } catch (UnlikeValidationPasswordException | UserAlreadyExistsException ignored) {
            }
        }
    }

    public void registerCredentials(String user, String pass, String vpass, Actor.Role role)
            throws UnlikeValidationPasswordException, IOException, UserAlreadyExistsException {
        assert user != null && pass != null && vpass != null && role != null;
        if (!pass.equals(vpass)) {
            throw new UnlikeValidationPasswordException("");
        }
        HashMap<String, UserEntry> store = userStore.readFrom();
        if (store.containsKey(user)) {
            throw new UserAlreadyExistsException("");
        }
        long uuid = idGenerator.nextUserId();
        store.put(user, new UserEntry(user, hash(pass), role, uuid));
        userStore.writeTo(store);
    }

    public UserEntry validateCredentials(String user, String pass)
            throws InvalidCredentialsException, IOException {
        assert user != null && pass != null;
        HashMap<String, UserEntry> store = userStore.readFrom();
        if (!store.containsKey(user)) {
            throw new InvalidCredentialsException("");
        }
        UserEntry entry = store.get(user);
        if (entry == null) {
            throw new IllegalStateException("");
        }
        if (!entry.hashedPassword.equals(hash(pass))) {
            throw new InvalidCredentialsException("");
        }
        return entry;
    }

    public void deleteCredentials(String user, String pass)
            throws InvalidCredentialsException, IOException {
        validateCredentials(user, pass);
        HashMap<String, UserEntry> store = userStore.readFrom();
        store.remove(user);
        userStore.writeTo(store);
    }

    public void updatePassword(String username, String currentPass, String newPass, String confirmPass)
            throws InvalidCredentialsException, UnlikeValidationPasswordException, IOException {
        assert username != null && currentPass != null && newPass != null && confirmPass != null;
        if (!newPass.equals(confirmPass)) {
            throw new UnlikeValidationPasswordException("");
        }
        HashMap<String, UserEntry> store = userStore.readFrom();
        UserEntry entry = store.get(username);
        if (entry == null || !entry.hashedPassword.equals(hash(currentPass))) {
            throw new InvalidCredentialsException("");
        }
        entry.hashedPassword = hash(newPass);
        userStore.writeTo(store);
    }

    public void updateUsername(String oldUsername, String newUsername)
            throws NoSuchUserException, UserAlreadyExistsException, IOException {
        assert oldUsername != null && newUsername != null;
        HashMap<String, UserEntry> store = userStore.readFrom();
        UserEntry entry = store.get(oldUsername);
        if (entry == null) {
            throw new NoSuchUserException("");
        }
        if (oldUsername.equals(newUsername)) {
            return;
        }
        if (store.containsKey(newUsername)) {
            throw new UserAlreadyExistsException("");
        }
        store.remove(oldUsername);
        entry.username = newUsername;
        store.put(newUsername, entry);
        userStore.writeTo(store);
    }

    public HashMap<String, UserEntry> getAllUsers() throws IOException {
        return userStore.readFrom();
    }

    private String hash(String raw) {
        return Base64.getEncoder().encodeToString(md.digest(raw.getBytes(StandardCharsets.UTF_8)));
    }
}
