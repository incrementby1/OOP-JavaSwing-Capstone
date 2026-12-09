package morsel.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import morsel.model.actors.Actor;
import morsel.model.data.UserEntry;
import morsel.model.exceptions.InvalidCredentialsException;
import morsel.model.exceptions.NoSuchUserException;
import morsel.model.exceptions.UnlikeValidationPasswordException;
import morsel.model.exceptions.UserAlreadyExistsException;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Objects;

/**
 * Handles user registration, authentication, password hashing, and profile updates.
 * Stores userStore.json as a non-redundant JSON array of UserEntry objects (auto-migrating legacy map files).
 */
public class AuthService {

    private final IdGenerator idGenerator;
    private final StorageService<List<UserEntry>> userStore;
    private final MessageDigest md;

    public AuthService(String dataDir, IdGenerator idGenerator) throws IOException, NoSuchAlgorithmException {
        this.idGenerator = idGenerator;
        this.md = MessageDigest.getInstance("SHA-256");

        String storePath = dataDir + "/userStore.json";
        migrateLegacyMapStoreIfNeeded(storePath);

        this.userStore = new StorageService<>(
                storePath,
                new TypeReference<>() {},
                ArrayList::new
        );
        seedDefaultAdminIfEmpty();
    }

    private void migrateLegacyMapStoreIfNeeded(String storePath) throws IOException {
        File file = new File(storePath);
        if (!file.exists() || file.length() == 0) {
            return;
        }
        ObjectMapper mapper = new ObjectMapper();
        JsonNode root = mapper.readTree(file);
        if (root != null && root.isObject()) {
            List<UserEntry> migrated = new ArrayList<>();
            root.fields().forEachRemaining(field -> {
                UserEntry entry = mapper.convertValue(field.getValue(), UserEntry.class);
                if (entry != null) {
                    if (entry.username == null || entry.username.isBlank()) {
                        entry.username = field.getKey();
                    }
                    migrated.add(entry);
                }
            });
            mapper.writerWithDefaultPrettyPrinter().writeValue(file, migrated);
        }
    }

    private void seedDefaultAdminIfEmpty() throws IOException {
        if (userStore.readFrom().isEmpty()) {
            try {
                registerCredentials("admin", "admin123", "admin123", Actor.Role.ADMIN);
            } catch (UnlikeValidationPasswordException | UserAlreadyExistsException ignored) {
            }
        }
    }

    public synchronized void registerCredentials(String user, String pass, String vpass, Actor.Role role)
            throws UnlikeValidationPasswordException, IOException, UserAlreadyExistsException {
        if (user == null || user.isBlank()) {
            throw new IllegalArgumentException("Username cannot be blank.");
        }
        if (pass == null || pass.isEmpty()) {
            throw new IllegalArgumentException("Password cannot be empty.");
        }
        if (vpass == null || role == null) {
            throw new IllegalArgumentException("Validation password and role are required.");
        }
        if (!pass.equals(vpass)) {
            throw new UnlikeValidationPasswordException("");
        }
        List<UserEntry> users = userStore.readFrom();
        if (findByUsername(users, user) != null) {
            throw new UserAlreadyExistsException("");
        }
        long uuid = idGenerator.nextUserId();
        users.add(new UserEntry(user, hash(pass), role, uuid));
        userStore.writeTo(users);
    }

    public synchronized UserEntry validateCredentials(String user, String pass)
            throws InvalidCredentialsException, IOException {
        if (user == null || pass == null) {
            throw new InvalidCredentialsException("");
        }
        UserEntry entry = findByUsername(userStore.readFrom(), user);
        if (entry == null || !Objects.equals(entry.hashedPassword, hash(pass))) {
            throw new InvalidCredentialsException("");
        }
        return entry;
    }

    public synchronized UserEntry deleteCredentials(String user, String pass)
            throws InvalidCredentialsException, IOException {
        UserEntry entry = validateCredentials(user, pass);
        List<UserEntry> users = userStore.readFrom();
        users.removeIf(u -> u != null && user.equals(u.username));
        userStore.writeTo(users);
        return entry;
    }

    public synchronized void updatePassword(String username, String currentPass, String newPass, String confirmPass)
            throws InvalidCredentialsException, UnlikeValidationPasswordException, IOException {
        if (username == null || currentPass == null || newPass == null || confirmPass == null) {
            throw new IllegalArgumentException("Password fields cannot be null.");
        }
        if (newPass.isEmpty()) {
            throw new IllegalArgumentException("New password cannot be empty.");
        }
        if (!newPass.equals(confirmPass)) {
            throw new UnlikeValidationPasswordException("");
        }
        List<UserEntry> users = userStore.readFrom();
        UserEntry entry = findByUsername(users, username);
        if (entry == null || !Objects.equals(entry.hashedPassword, hash(currentPass))) {
            throw new InvalidCredentialsException("");
        }
        entry.hashedPassword = hash(newPass);
        userStore.writeTo(users);
    }

    public synchronized UserEntry updateUsername(String oldUsername, String newUsername)
            throws NoSuchUserException, UserAlreadyExistsException, IOException {
        if (oldUsername == null || newUsername == null || newUsername.isBlank()) {
            throw new IllegalArgumentException("Username cannot be blank.");
        }
        List<UserEntry> users = userStore.readFrom();
        UserEntry entry = findByUsername(users, oldUsername);
        if (entry == null) {
            throw new NoSuchUserException("");
        }
        if (oldUsername.equals(newUsername)) {
            return entry;
        }
        if (findByUsername(users, newUsername) != null) {
            throw new UserAlreadyExistsException("");
        }
        entry.username = newUsername;
        userStore.writeTo(users);
        return entry;
    }

    public synchronized HashMap<String, UserEntry> getAllUsers() throws IOException {
        HashMap<String, UserEntry> map = new LinkedHashMap<>();
        for (UserEntry entry : userStore.readFrom()) {
            if (entry != null && entry.username != null) {
                map.put(entry.username, entry);
            }
        }
        return map;
    }

    public synchronized long getMaxUserId() throws IOException {
        return userStore.readFrom().stream()
                .filter(u -> u != null)
                .mapToLong(u -> u.uuid)
                .max()
                .orElse(-1L);
    }

    private UserEntry findByUsername(List<UserEntry> users, String username) {
        for (UserEntry entry : users) {
            if (entry != null && username.equals(entry.username)) {
                return entry;
            }
        }
        return null;
    }

    private synchronized String hash(String raw) {
        return Base64.getEncoder().encodeToString(md.digest(raw.getBytes(StandardCharsets.UTF_8)));
    }
}
