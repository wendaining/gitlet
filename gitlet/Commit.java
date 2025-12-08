package gitlet;

import java.io.File;
import java.io.Serializable;
import java.util.*;


/**
 * Represents a gitlet commit object.
 * 先想想Commit类应该具有怎样的成员
 * 父类指针、message、一个数据结构可以存储若干个指向blob的指针、提交时间
 *
 * @author Kiriao
 */
public class Commit implements Serializable {
    /*
     * List all instance variables of the Commit class here with a useful
     * comment above them describing what that variable represents and how that
     * variable is used. We've provided one example for `message`.
     */

    /**
     * The message of this Commit.
     */
    private final String message;
    /**
     * The first father of this commit (ID)
     */
    private final String parent;
    /**
     * The second father of this commit(ID), only appears when merge happens
     */
    private final String secondParent;
    /**
     * storage blob. Key: fileName, Value: the SHA1 hash of a blob
     */
    private final TreeMap<String, String> blobs;
    /**
     * The timestamp of this commit
     */
    private Date timestamp;
    /**
     * the SHA1 hash of this object
     */

    public static final File DIR = Repository.COMMITS_DIR;

    // 维护持久化
    public void save() {
        File newCommit = Utils.join(DIR, this.getID());
        Utils.writeObject(newCommit, this);
    }

    // constructor for init commit
    // 对于Commit和Blob，持久化在构造函数内完成
    public Commit() {
        message = "initial commit";
        parent = null;
        secondParent = null;
        blobs = new TreeMap<>();
        timestamp = new Date(0);
        save();
    }

    public Commit(String mes, String par) {
        message = mes;
        parent = par;
        secondParent = null;
        blobs = new TreeMap<>();
        // 这个parent是父节点的CommitID
        Commit parentCommit = getCommitByID(par);
        // 找到暂存区
        StagingArea stagingArea = StagingArea.getStagingArea();
        // 如果没有文件被暂存则终止，打印No changes added to the commit.
        if (stagingArea.isEmpty()) {
            Utils.exitWithError("No changes added to the commit.");
        }
        // 推入父节点的所有Blob
        for (Map.Entry<String, String> entry : parentCommit.getBlobs().entrySet()) {
            // Key: fileName, Value: the SHA1 hash of a blob
            String filename = entry.getKey();
            String blobID = entry.getValue();
            if (!stagingArea.isInRemoval(filename)) {
                blobs.put(filename, blobID);
            }
        }
        // 推入暂存区的所有Blob
        for (Map.Entry<String, String> entry : stagingArea.getStagedFiles().entrySet()) {
            String filename = entry.getKey();
            String blobID = entry.getValue();
            blobs.put(filename, blobID);
        }
        // 更新时间
        timestamp = new Date();
        // 持久化保存
        save();
    }

    // 用于 merge 提交的构造函数：给定 message、两个 parent 的 SHA-1
    public Commit(String mes, String par, String secPar) {
        message = mes;
        parent = par;
        secondParent = secPar;
        blobs = new TreeMap<>();
        // 这个parent是父节点的CommitID
        Commit parentCommit = getCommitByID(par);
        // 找到暂存区
        StagingArea stagingArea = StagingArea.getStagingArea();
        // 如果没有文件被暂存则终止，打印No changes added to the commit.
        if (stagingArea.isEmpty()) {
            Utils.exitWithError("No changes added to the commit.");
        }
        // 推入父节点的所有Blob
        for (Map.Entry<String, String> entry : parentCommit.getBlobs().entrySet()) {
            // Key: fileName, Value: the SHA1 hash of a blob
            String filename = entry.getKey();
            String blobID = entry.getValue();
            if (!stagingArea.isInRemoval(filename)) {
                blobs.put(filename, blobID);
            }
        }
        // 推入暂存区的所有Blob
        for (Map.Entry<String, String> entry : stagingArea.getStagedFiles().entrySet()) {
            String filename = entry.getKey();
            String blobID = entry.getValue();
            blobs.put(filename, blobID);
        }
        // 更新时间
        timestamp = new Date();
        // 持久化保存
        save();
    }


    // 名为filename的文件名是否在这个提交中存在
    public boolean hasFile(String filename) {
        return blobs.containsKey(filename);
    }

    // 获取名为filename的文件的BlobID
    public String getBlobID(String filename) {
        if (!hasFile(filename)) {
            return null;
        }
        return blobs.get(filename);
    }

    public String getMessage() {
        return message;
    }

    public String getID() {
        // GPT说，对于Blob类和Commit类，我们认为文件名是SHA1，文件写入的内容是类的序列化，这是正确的。
        // **但是这个SHA1，不能是`Utils.sha1(this)`，因为这个东西影响因素太多了，我们的期望是只要他内容一样SHA1就是一样的，这个方式做不到这一点**
        //比较好的方式是使用`Utils.sha1(...，这里面放所有内容)`
        //所以我得对Commit类和Blob类进行这样的一个修改 (2025.11.4 14:30)

        // return Utils.sha1(message, parent, secondParent, blobs, timestamp);

        // 2025-11-04 17:27:38 修正：
        // 观察Utils.sha1(Object ...val)函数，里面允许传入的对象只有String和bytes[]
        // 所以放blobs和Date timestamp是不可行的，得想个方法
        StringBuilder blobStr = new StringBuilder();
        for (Map.Entry<String, String> entry : blobs.entrySet()) {
            blobStr.append(entry.getKey() + entry.getValue());
        }
        String parStr = (parent == null) ? "" : parent;
        String secondParStr = (secondParent == null) ? "" : secondParent;
        String timeStampStr = Long.toString(timestamp.getTime());
        return Utils.sha1(message, parStr, secondParStr, blobStr.toString(), timeStampStr);
    }

    public static Commit getCommitByID(String commitID) {
        if (commitID == null) {
            return null;
        }
        File curFile = Utils.join(DIR, commitID);
        if (!curFile.exists()) {
            return null;
        }
        return Utils.readObject(curFile, Commit.class);
    }

    public Map<String, String> getBlobs() {
        return blobs;
    }

    public boolean hasMerged() {
        return secondParent != null;
    }

    public boolean hasParent() {
        return parent != null || secondParent != null;
    }

    // 打印单个Commit的日志
    public void printSingleLog() {
        String commitID = getID();
        System.out.println("===");
        System.out.println("commit " + commitID);
        if (hasMerged()) {
            System.out.println("Merge: "
                    + parent.substring(0, 7)
                    + " "
                    + secondParent.substring(0, 7));
        }
        System.out.println("Date: " + String.format(Locale.ENGLISH,
                    "%1$ta %1$tb %1$td %1$tT %1$tY %1$tz", timestamp));
        System.out.println(message);
        System.out.println();
    }

    public Commit getFirstParentCommit() {
        return Commit.getCommitByID(parent);
    }
    public String getFirstParentCommitID() {
        return parent;
    }

    public Commit getSecondParentCommit() {
        return Commit.getCommitByID(secondParent);
    }

    public String getSecondParentCommitID() {
        return secondParent;
    }

    /**
     * 对于少于40个字符的SHA-1标识符，取前缀，找到真实的ID。
     * 前提是不存在相同前缀的CommitID
     *
     * @param prefix
     * @return String
     */
    public static String convertPrefixToCommitID(String prefix) {
        if (prefix.length() > Repository.SHA1_LEN) {
            Utils.exitWithError("No commit with that id exists.");
        }
        if (prefix.length() == Repository.SHA1_LEN) {
            if (!Utils.join(DIR, prefix).exists()) {
                Utils.exitWithError("No commit with that id exists.");
            }
            return prefix;
        }
        List<String> historyCommits = Utils.plainFilenamesIn(DIR);
        String ansID = new String();
        boolean flag = false;
        if (historyCommits != null) {
            for (String commitID : historyCommits) {
                if (commitID.startsWith(prefix)) {
                    if (flag) {
                        // spec没说？
                        Utils.exitWithError("Ambiguous prefix.");
                    }
                    ansID = commitID;
                    flag = true;
                }
            }
        }
        if (!flag) {
            Utils.exitWithError("No commit with that id exists.");
        }
        return ansID;
    }

    /**
     * 得到Commit this的所有祖先的集合
     *
     * @return Set<String>
     */
    public Set<String> collectAllAncestors() {
        HashSet<String> ans = new HashSet<>();
        Stack<Commit> stack = new Stack<>();
        stack.push(this);
        while (!stack.isEmpty()) {
            Commit cur = stack.pop();
            if (cur == null) {
                continue;
            }
            String id = cur.getID();
            if (ans.contains(id)) {
                continue;
            }
            ans.add(id);
            if (cur.getFirstParentCommit() != null) {
                stack.push(cur.getFirstParentCommit());
            }
            if (cur.getSecondParentCommit() != null) {
                stack.push(cur.getSecondParentCommit());
            }
        }
        return ans;
    }

    /**
     * 找到两个提交的最近公共祖先（split point）。
     *
     * @param c1 第一个提交（例如当前分支的 head）
     * @param c2 第二个提交（例如给定分支的 head）
     * @return 最近公共祖先 Commit（不会为 null，除非输入不合法）
     */
    public static Commit findSplitPoint(Commit c1, Commit c2) {
        if (c1 == null || c2 == null) {
            return null;
        }
        // 收集c1的所有祖先（包括c1本身），放到一个集合anc1
        Set<String> anc1 = c1.collectAllAncestors();
        Queue<Commit> q = new ArrayDeque<>();
        Set<String> vis = new HashSet<>();
        q.add(c2);
        while (!q.isEmpty()) {
            Commit cur = q.poll();
            if (cur == null) {
                continue;
            }
            String id = cur.getID();
            if (vis.contains(id)) {
                continue;
            }
            vis.add(id);
            if (anc1.contains(id)) {
                return cur;
            }
            if (cur.getFirstParentCommit() != null) {
                q.add(cur.getFirstParentCommit());
            }
            if (cur.getSecondParentCommit() != null) {
                q.add(cur.getSecondParentCommit());
            }
        }
        return null;
    }

    private static void checkoutBlobToCWD(String filename, String blobID) {
        File file = Utils.join(Repository.CWD, filename);
        byte[] content = Blob.getBlobByID(blobID).getContent();
        Utils.writeContents(file, content);
        StagingArea.getStagingArea().add(filename);
    }

    private static void writeConflictFile(String filename, String headBlobID, String givenBlobID) {
        File file = Utils.join(Repository.CWD, filename);
        String headContent = "";
        String givenContent = "";
        if (headBlobID != null) {
            headContent = new String(Blob.getBlobByID(headBlobID).getContent());
        }
        if (givenBlobID != null) {
            givenContent = new String(Blob.getBlobByID(givenBlobID).getContent());
        }
        String conflict =
                "<<<<<<< HEAD\n"
                        + headContent
                        + "=======\n"
                        + givenContent
                        + ">>>>>>>\n";
        Utils.writeContents(file, conflict);
        StagingArea.getStagingArea().add(filename);
    }

    public static boolean merge(Commit head, Commit given, Commit split) {
        boolean hasConflict = false;
        // 收集所有文件名
        Set<String> filenames = new HashSet<>();
        filenames.addAll(head.blobs.keySet());
        filenames.addAll(given.blobs.keySet());
        filenames.addAll(split.blobs.keySet());
        for (String name : filenames) {
            String H = head.getBlobID(name);
            String G = given.getBlobID(name);
            String S = split.getBlobID(name);
            if (Objects.equals(H, G)) {
                // 这已经覆盖了三种情况:
                // 1. H==G==S (Spec 1: 完全没变) -> continue
                // 2. H==G, 但 H!=S (Spec 3: 以相同方式修改) -> continue
                // 3. H==G==null, S!=null (Spec 3: 都被删除) -> continue
                // 在所有这些情况下，我们都什么都不做
                continue;
            }
            // --- 到达这里，我们一定知道 H != G ---
            // 情况 B: H == S
            // H 和 S 相同，意味着 H 未变。
            // 又因为 H != G (来自情况A)，所以 G 肯定不等于 S。
            // 这意味着：current 未变，given 改变了 (G != S)
            if (Objects.equals(H, S)) {
                if (G != null) {
                    checkoutBlobToCWD(name, G);
                } else {
                    StagingArea.getStagingArea().rm(name);
                }
                continue;
            }
            // --- 到达这里，我们知道 H != G 且 H != S ---
            // 情况 C: G == S
            // G 和 S 相同，意味着 G 未变。
            // 又因为 H != G (来自情况A)，所以 H 肯定不等于 S。
            // 这意味着：given 未变，current 改变了 (H != S)
            if (Objects.equals(G, S)) {
                // 这覆盖了 Spec 2, 4, 7
                // Spec 要求我们 "remain as they are"，所以什么都不做
                continue;
            }
            // --- 到达这里，我们知道 H != G, H != S, 且 G != S ---
            // 情况 D: 冲突
            // 所有人都互不相同 (或者存在 S=null, H!=G 的情况)
            hasConflict = true;
            writeConflictFile(name, H, G);
        }
        return hasConflict;
    }

}
