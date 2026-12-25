package ga2.compat.swing;

import java.util.HashMap;

public class ActionMap {
    private final HashMap<Object, Action> map = new HashMap<>();
    public void put(Object key, Action action) { map.put(key, action); }
    public Action get(Object key) { return map.get(key); }
}
