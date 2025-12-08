package gitlet;

import java.io.File;
import java.io.IOException;
import java.io.Serializable;
import java.util.Map;
import java.util.TreeMap;

public class Branches implements Serializable {
    public static final File DIR = Utils.join(Repository.GITLET_DIR, "branches");
    // 由分支名 -> 这个分支的最新的Commit 的 ID
    private TreeMap<String, String> branches;
    public Branches()  {
        branches = new TreeMap<>();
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

    // 持久化的操作
    private void save() {
        Utils.writeObject(DIR, this);
    }

    /** 将key: 分支名，value: 分支指向的最新提交的ID推入分支
     *
     * @param key
     * @param value
     */
    public void put(String key, String value) {
        branches.put(key, value);
        save();
    }

    public void putRemotely(String key, String value) {
        branches.put(key, value);
    }

    /** 将key: 分支名给删除
     *
     * @param key
     */
    public void remove(String key) {
        branches.remove(key);
        save();
    }

    public boolean containsBranch(String key) {
        return branches.containsKey(key);
    }
    public static Branches getBranches() {
        return Utils.readObject(DIR, Branches.class);
    }

    /** 获取这个分支上的最新提交的ID
     *
     * @param branch
     */
    public String getCommitID(String branch) {
        return branches.get(branch);
    }

    /** 获取当前分支上的最新提交
     *
     * @param branch
     */
    public Commit getCommit(String branch) {
        return Commit.getCommitByID(getCommitID(branch));
    }

    // 获取当前分支（头指针指向的）分支上的最新提交
    public static Commit getHeadCommit() {
        // 大概解释一下这个一大堆getter嵌套的逻辑：
        // Head.getHead() 返回目前的头指针
        // Head.getHead().getCurBranch()) 返回一个String branch，就是头指针指向的分支名
        // getBranches().getCommitID(String branch) 因为Branches类里面存的是一个branchName -> 最新CommitID的哈希，
        // 把刚刚的branch名 传参进去，直接得到这条分支上最新的CommitID
        // Commit.getCommitByID(String ID) Commit类的静态方法，通过ID获得一个Commit

        // 2025-11-05 11:04:16: 用一个封装函数getHeadCommitID()简化了逻辑
        return Commit.getCommitByID(getHeadCommitID());
    }

    // 获取当前分支（头指针指向的）分支上的最新提交的ID
    public static String getHeadCommitID() {
        return getBranches().branches.get(Head.getHead().getCurBranch());
    }

    // 打印所有分支。字符串按照字典序打印，同时如果是当前分支就在前面加星号
    public void printBranches() {
        System.out.println("=== Branches ===");
        for (Map.Entry<String, String> entry : this.branches.entrySet()) {
            String branchName = entry.getKey();
            // 如果是当前分支
            if (branchName.equals(Head.getHead().getCurBranch())) {
                System.out.print("*");
            }
            System.out.println(branchName);
        }
        System.out.println();
    }
}
