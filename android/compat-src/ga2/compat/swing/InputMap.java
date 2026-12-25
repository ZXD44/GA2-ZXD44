package ga2.compat.swing;

import java.util.HashMap;

public class InputMap {
    private final HashMap<Object, Object> map = new HashMap<>();
    public void put(KeyStroke keyStroke, Object actionMapKey) { map.put(keyStroke, actionMapKey); }
    public Object get(KeyStroke keyStroke) { return map.get(keyStroke); }
}
