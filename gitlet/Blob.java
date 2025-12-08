package gitlet;
import java.io.File;
import java.io.Serializable;

// Blob类
public class Blob implements Serializable {
    public static final File DIR = Repository.BLOBS_DIR;

    private final String filename;
    private final byte[] content;
    public Blob(File file) {
        filename = file.getName();
        content = Utils.readContents(file);
        // 这个情况是避免在add的时候，这个文件实际上没改动，还要新建一个Blob文件的问题
        if (!Utils.join(DIR, getID()).exists()) {
            save();
        }
    }

    // 持久化
    public void save() {
        Utils.writeObject(Utils.join(DIR, getID()), this);
    }

    public String getFileName() {
        return filename;
    }
    public byte[] getContent() {
        return content;
    }

    public String getID() {
        // GPT说，对于Blob类和Commit类，我们认为文件名是SHA1，文件写入的内容是类的序列化，这是正确的。
        // **但是这个SHA1，不能是`Utils.sha1(this)`，因为这个东西影响因素太多了，我们的期望是只要他内容一样SHA1就是一样的，这个方式做不到这一点**
        //比较好的方式是使用`Utils.sha1(...，这里面放所有内容)`
        //所以我得对Commit类和Blob类进行这样的一个修改 (2025.11.4 14:30)
        return Utils.sha1(filename, content);
    }

    // 根据SHA1哈希值（id）获得Blob
    public static Blob getBlobByID(String id) {
        return Utils.readObject(Utils.join(DIR, id), Blob.class);
    }
}
