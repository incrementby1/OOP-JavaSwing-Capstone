package morsel.service;

import com.fasterxml.jackson.core.type.TypeReference;

import java.io.IOException;

/**
 * Persists and generates sequential IDs for users, orders, and menu items.
 */
public class IdGenerator {

    public static class SharedState {
        public long uuid = 0;
        public long oid = 0;
        public long mid = 1;
    }

    private final StorageService<SharedState> stateStore;

    public IdGenerator(String dataDir) throws IOException {
        this.stateStore = new StorageService<>(
                dataDir + "/sharedState.json",
                new TypeReference<>() {},
                SharedState::new
        );
    }

    public long nextUserId() throws IOException {
        SharedState state = stateStore.readFrom();
        long id = state.uuid++;
        stateStore.writeTo(state);
        return id;
    }

    public long nextOrderId() throws IOException {
        SharedState state = stateStore.readFrom();
        long id = state.oid++;
        stateStore.writeTo(state);
        return id;
    }

    public long nextMenuItemId() throws IOException {
        SharedState state = stateStore.readFrom();
        long id = state.mid++;
        stateStore.writeTo(state);
        return id;
    }
}
