package gitlet;

import java.io.File;
import java.io.IOException;
import java.io.Serializable;

public class Head implements Serializable {
    private static final File DIR = Utils.join(Repository.GITLET_DIR, "HEAD");

    private String curBranch;

    public Head() {
        if (!DIR.exists()) {
            try {
                DIR.createNewFile();
            } catch (IOException e) {
                Utils.exitWithError(e.toString());
            }
        }
        curBranch = "master";
        save();
    }

    // 单一全局的类，在类里面就完成持久化
    private void save() {
        Utils.writeObject(DIR, this);
    }

    public void changeCurBranch(String now) {
        curBranch = now;
        save();
    }

    public String getCurBranch() {
        return curBranch;
    }

    public static Head getHead() {
        return Utils.readObject(DIR, Head.class);
    }
}
