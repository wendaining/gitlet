package gitlet;

import java.io.File;
import java.io.IOException;
import java.io.Serializable;
import java.util.*;

import static gitlet.Utils.join;

public class Remote implements Serializable {
    static File DIR = join(Repository.GITLET_DIR, "remote");
    private TreeMap<String, String> remote;
    public Remote() {
        remote = new TreeMap<>();
        if (!DIR.exists()) {
            if (!DIR.exists()) {
                try {
                    DIR.createNewFile();
                } catch (IOException e) {
                    Utils.exitWithError(e.toString());
                }
            }
        }
        save();
    }
    private void save() {
        Utils.writeObject(DIR, this);
    }
    public static Remote getRemote() {
        return Utils.readObject(DIR, Remote.class);
    }
    public void put(String key, String value) {
        remote.put(key, value);
        save();
    }
    public void remove(String key) {
        remote.remove(key);
        save();
    }
    public String get(String key) {
        return remote.get(key);
    }
    public boolean containsRemote(String remoteName) {
        return remote.containsKey(remoteName);
    }

}
