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

    public synchronized long nextUserId() throws IOException {
        SharedState state = stateStore.readFrom();
        long id = state.uuid++;
        stateStore.writeTo(state);
        return id;
    }

    public synchronized long nextOrderId() throws IOException {
        SharedState state = stateStore.readFrom();
        long id = state.oid++;
        stateStore.writeTo(state);
        return id;
    }

    public synchronized long nextMenuItemId() throws IOException {
        SharedState state = stateStore.readFrom();
        long id = state.mid++;
        stateStore.writeTo(state);
        return id;
    }

    /**
     * Advances persisted counters so newly generated IDs never collide with existing store entries.
     */
    public synchronized void ensureMinimumIds(long minUuid, long minOid, long minMid) throws IOException {
        SharedState state = stateStore.readFrom();
        boolean changed = false;
        if (state.uuid < minUuid) {
            state.uuid = minUuid;
            changed = true;
        }
        if (state.oid < minOid) {
            state.oid = minOid;
            changed = true;
        }
        if (state.mid < minMid) {
            state.mid = minMid;
            changed = true;
        }
        if (changed) {
            stateStore.writeTo(state);
        }
    }
}
