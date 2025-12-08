package gitlet;

import java.io.File;
import java.io.IOException;
import java.util.*;

import static gitlet.Utils.*;


/**
 * Represents a gitlet repository.
 *
 * @author Kiriao
 */
public class Repository {
    /**
     * The current working directory.
     */
    public static final File CWD = new File(System.getProperty("user.dir"));
    /**
     * The .gitlet directory.
     */
    public static final File GITLET_DIR = join(CWD, ".gitlet");
    /**
     * the objects directory
     */
    public static final File OBJECTS_DIR = join(GITLET_DIR, "objects");
    /**
     * the blobs directory
     */
    public static final File BLOBS_DIR = join(OBJECTS_DIR, "blobs");
    /**
     * the commits directory
     */
    public static final File COMMITS_DIR = join(OBJECTS_DIR, "commits");

    public static final int SHA1_LEN = 40;


    // 写Main的各种命令的时候才意识到一个repo好像自己是不能实例化的，主要原因是位置放在Main的哪里都很奇怪
    // repo里面其实也没有非静态变量，也是一堆有的没的方法，**静态的成员全都是一大堆固定的路径罢了**
    //    private Head head;
    //    private Branches branches;
    //    private StagingArea stagingArea;

    // repo全是静态的东西，取出来也没什么用
    //    static public Repository getRepository() {
    //        return Utils.readObject(REPOSITORY, Repository.class);
    //    }
    //    private void save() {
    //        Utils.writeObject(REPOSITORY, this);
    //    }

    // methods for command


    public static void init() {
        // 建立.gitlet下面一系列初始化文件和文件夹
        if (!GITLET_DIR.exists()) {
            GITLET_DIR.mkdir();
        } else {
            Utils.exitWithError("A Gitlet version-control system already "
                    + "exists in the current directory.");
        }
        if (!OBJECTS_DIR.exists()) {
            OBJECTS_DIR.mkdir();
        }
        if (!BLOBS_DIR.exists()) {
            BLOBS_DIR.mkdir();
        }
        if (!COMMITS_DIR.exists()) {
            COMMITS_DIR.mkdir();
        }
        // 解决方案：在构造函数里面直接新建临时的对象
        Head head = new Head();
        Branches branches = new Branches();
        StagingArea stagingArea = new StagingArea();
        Remote remote = new Remote();
        Commit initCommit = new Commit();
        branches.put(head.getCurBranch(), initCommit.getID());
        initCommit.save();
    }

    public static void add(String filename) {
        StagingArea.getStagingArea().add(filename);
    }

    public static void commit(String message) {
        String parentCommitID = Branches.getHeadCommitID();
        Commit commit = new Commit(message, parentCommitID);
        StagingArea.getStagingArea().clear();
        Branches.getBranches().put(Head.getHead().getCurBranch(), commit.getID());
    }

    public static void rm(String filename) {
        StagingArea.getStagingArea().rm(filename);
    }

    public static void log() {
        // 从最新的Commit开始一路迭代下去
        // 当前头指针指向的Commit
        Commit curCommit = Branches.getHeadCommit();
        while (true) {
            curCommit.printSingleLog();
            if (!curCommit.hasParent()) {
                break;
            }
            curCommit = curCommit.getFirstParentCommit();
        }
    }

    public static void globalLog() {
        List<String> commitHistory = Utils.plainFilenamesIn(Commit.DIR);
        if (commitHistory != null) {
            for (String commitID : commitHistory) {
                Commit.getCommitByID(commitID).printSingleLog();
            }
        }
    }

    public static void find(String message) {
        List<String> commitHistory = Utils.plainFilenamesIn(Commit.DIR);
        boolean flag = false;
        if (commitHistory != null) {
            for (String commitID : commitHistory) {
                if (Commit.getCommitByID(commitID).getMessage().equals(message)) {
                    flag = true;
                    System.out.println(commitID);
                }
            }
        }
        if (!flag) {
            exitWithError("Found no commit with that message.");
        }
    }

    public static void status() {
        Branches.getBranches().printBranches();
        StagingArea.getStagingArea().printStagingArea();
    }

    private static void overwriteFile(File file, byte[] content) {
        try {
            if (!file.exists()) {
                file.createNewFile();
            }
            Utils.writeContents(file, content);
        } catch (IOException e) {
            Utils.exitWithError(e.toString());
        }
    }

    public static void checkUntrackedFiles(Commit target, Commit current) {
        for (String filename : target.getBlobs().keySet()) {
            File file = Utils.join(CWD, filename);
            if (file.exists() && file.isFile() && !current.hasFile(filename)) {
                Utils.exitWithError("There is an untracked file in the way; "
                        + "delete it, or add and commit it first.");
            }
        }
    }

    /**
     * 将工作区恢复到指定Commit target的状态
     *
     * @param target
     * @param current
     */
    private static void restoreCommitSnapshot(Commit target, Commit current) {
        // 检查是否有未跟踪文件会被覆盖
        checkUntrackedFiles(target, current);
        // 写入目标 commit 的所有文件
        for (Map.Entry<String, String> entry : target.getBlobs().entrySet()) {
            String filename = entry.getKey();
            String blobID = entry.getValue();
            byte[] content = Blob.getBlobByID(blobID).getContent();
            overwriteFile(Utils.join(CWD, filename), content);
        }
        // 删除当前 commit 中存在但目标 commit 不存在的文件
        for (Map.Entry<String, String> entry : current.getBlobs().entrySet()) {
            String filename = entry.getKey();
            if (!target.hasFile(filename)) {
                File file = Utils.join(CWD, filename);
                Utils.restrictedDelete(file);
            }
        }
    }

    /**
     * 取头提交中名为filename的文件，写入CWD或者覆盖CWD中的重名文件，不暂存新版本的文件
     *
     * @param filename
     */
    private static void checkoutLatestFile(String filename) {
        File curFile = Utils.join(CWD, filename);
        Commit headCommit = Branches.getHeadCommit();
        if (!headCommit.hasFile(filename)) {
            Utils.exitWithError("File does not exist in that commit.");
        }
        // 获取头提交中的这个文件内容
        byte[] content = Blob.getBlobByID(headCommit.getBlobID(filename)).getContent();
        // 新建或覆写
        overwriteFile(curFile, content);
    }

    /**
     * 取这个branch的头提交里面的所有文件然后写入（覆盖）CWD，
     * 删除CWD中所有于当前分支被跟踪但是不存在于目标分支的文件，
     * 且最后将头指针指向branch。
     * 除非签出分支是当前分支，否则暂存区将被清空
     *
     * @param branch
     */
    private static void checkoutBranchName(String branch) {
        // 如果这个分支不存在，错误退出
        if (!Branches.getBranches().containsBranch(branch)) {
            Utils.exitWithError("No such branch exists.");
        }
        // 如果目标分支就是当前分支，错误退出
        if (branch.equals(Head.getHead().getCurBranch())) {
            Utils.exitWithError("No need to checkout the current branch.");
        }
        Commit target = Branches.getBranches().getCommit(branch);
        Commit head = Branches.getHeadCommit();
        restoreCommitSnapshot(target, head);
        Head.getHead().changeCurBranch(branch);
        StagingArea.getStagingArea().clear();
    }

    /**
     * 获得指定targetIDprefix的提交里面的指定文件，写入/覆写入CWD
     *
     * @param targetIDprefix
     * @param filename
     */
    private static void checkoutCommitID(String targetIDprefix, String filename) {
        // 转前缀为targetID
        String targetID = Commit.convertPrefixToCommitID(targetIDprefix);
        // 如果不存在这个Commit，这个错误判断在上面的convert方法中实现了
        Commit target = Commit.getCommitByID(targetID);
        if (!target.hasFile(filename)) {
            Utils.exitWithError("File does not exist in that commit.");
        }
        File file = Utils.join(CWD, filename);
        byte[] content = Blob.getBlobByID(target.getBlobID(filename)).getContent();
        overwriteFile(file, content);
    }

    public static void checkout(String[] args) {
        if (args.length == 2) {
            // checkout [branchname]
            checkoutBranchName(args[1]);
        } else if (args.length == 3) {
            // checkout -- [filename]
            if (!args[1].equals("--")) {
                Utils.exitWithError("Incorrect operands.");
            }
            checkoutLatestFile(args[2]);
        } else if (args.length == 4) {
            // checkout [commit id] -- [filename]
            if (!args[2].equals("--")) {
                Utils.exitWithError("Incorrect operands.");
            }
            checkoutCommitID(args[1], args[3]);
        } else {
            Utils.exitWithError("Incorrect operands.");
        }
    }

    public static void branch(String branchName) {
        if (Branches.getBranches().containsBranch(branchName)) {
            Utils.exitWithError("A branch with that name already exists.");
        }
        Branches.getBranches().put(branchName, Branches.getHeadCommitID());
    }

    public static void rmBranch(String branchName) {
        if (!Branches.getBranches().containsBranch(branchName)) {
            Utils.exitWithError("A branch with that name does not exist.");
        } else if (branchName.equals(Head.getHead().getCurBranch())) {
            Utils.exitWithError("Cannot remove the current branch.");
        }
        Branches.getBranches().remove(branchName);
    }

    public static void reset(String targetIDprefix) {
        String targetID = Commit.convertPrefixToCommitID(targetIDprefix);
        Commit target = Commit.getCommitByID(targetID);
        Commit headCommit = Branches.getHeadCommit();
        // 简而言之，把CWD复刻到commit的状态
        // 先把文件覆写或创建，再删除commit中没有而headCommit中有(也就是CWD中有)的文件
        restoreCommitSnapshot(target, headCommit);
        // 将当前分支的头节点移动到该提交节点
        Branches.getBranches().put(Head.getHead().getCurBranch(), targetID);
        // 清空暂存区
        StagingArea.getStagingArea().clear();
    }

    public static void merge(String branchName) {
        if (!StagingArea.getStagingArea().isEmpty()) {
            Utils.exitWithError("You have uncommitted changes.");
        }
        if (!Branches.getBranches().containsBranch(branchName)) {
            Utils.exitWithError("A branch with that name does not exist.");
        }
        if (branchName.equals(Head.getHead().getCurBranch())) {
            Utils.exitWithError("Cannot merge a branch with itself.");
        }
        Commit head = Branches.getHeadCommit();
        Commit given = Commit.getCommitByID(Branches.getBranches().getCommitID(branchName));
        Commit split = Commit.findSplitPoint(head, given);
        // 2. Fast-forward
        if (split.getID().equals(given.getID())) {
            Utils.exitWithError("Given branch is an ancestor of the current branch.");
        }
        // 检查是否会覆盖未跟踪文件
        checkUntrackedFiles(given, head);
        if (split.getID().equals(head.getID())) {
            checkoutBranchName(branchName);
            Utils.exitWithError("Current branch fast-forwarded.");
        }
        // 3. 执行真正的 merge
        boolean conflict = Commit.merge(head, given, split);
        // 4. 生成合并提交
        Commit newCommit = new Commit(
                "Merged " + branchName + " into " + Head.getHead().getCurBranch() + ".",
                head.getID(), given.getID());
        // 更新 HEAD，清空暂存区
        Branches.getBranches().put(Head.getHead().getCurBranch(), newCommit.getID());
        StagingArea.getStagingArea().clear();
        if (conflict) {
            System.out.println("Encountered a merge conflict.");
        }
    }

    public static void addRemote(String remoteName, String remoteDir) {
        Remote remote = Remote.getRemote();
        if (remote.containsRemote(remoteName)) {
            Utils.exitWithError("A remote with that name already exists.");
        }
        remoteDir = Utils.normalizePath(remoteDir);
        remote.put(remoteName, remoteDir);
    }

    public static void rmRemote(String remoteName) {
        Remote remote = Remote.getRemote();
        if (!remote.containsRemote(remoteName)) {
            Utils.exitWithError("A remote with that name does not exist.");
        }
        remote.remove(remoteName);
    }

    public static void push(String remoteName, String remoteBranchName) {
        // 设置和加载远程仓库
        Remote remote = Remote.getRemote();
        String remoteDir = remote.get(remoteName);
        if (!new File(remoteDir).isDirectory()) {
            exitWithError("Remote directory not found.");
        }
        File remoteBranchesDir = join(remoteDir, "branches");
            Branches remoteBranches = readObject(remoteBranchesDir, Branches.class);
        if (!remoteBranches.containsBranch(remoteBranchName)) {
            exitWithError("That remote does not have that branch.");
        }
        // 检查 Fast-Forward 条件
        File remoteCommitsDir = join(remoteDir, "objects", "commits");
        File remoteBlobsDir = join(remoteDir, "objects", "blobs");
        Commit headCommit = Branches.getHeadCommit();
        String remoteHeadID = remoteBranches.getCommitID(remoteBranchName);
        File remoteHeadCommitFile = join(remoteCommitsDir, remoteHeadID);
        Commit remoteHeadCommit = readObject(remoteHeadCommitFile, Commit.class);
        if (!headCommit.collectAllAncestors().contains(remoteHeadCommit.getID())) {
            exitWithError("Please pull down remote changes before pushing.");
        }
        // --- 3. 复制对象
        Stack<String> commitStack = new Stack<>();
        commitStack.push(headCommit.getID());
        Set<String> visited = new HashSet<>();
        while (!commitStack.isEmpty()) {
            String commitID = commitStack.pop();
            if (commitID == null || visited.contains(commitID)) {
                continue;
            }
            visited.add(commitID);
            if (commitID.equals(remoteHeadID)) {
                continue;
            }
            Commit commitToCopy = Commit.getCommitByID(commitID);
            File localCommitFile = join(Repository.COMMITS_DIR, commitID);
            copyObject(localCommitFile, remoteCommitsDir);
            for (String blobID : commitToCopy.getBlobs().values()) {
                File localBlobFile = Utils.join(Blob.DIR, blobID);
                copyObject(localBlobFile, remoteBlobsDir);
            }
            if (commitToCopy.getFirstParentCommitID() != null) {
                commitStack.push(commitToCopy.getFirstParentCommitID());
            }
            if (commitToCopy.getSecondParentCommitID() != null) {
                commitStack.push(commitToCopy.getSecondParentCommitID());
            }
        }
        // --- 4. 更新远程分支指针 ---
        remoteBranches.putRemotely(remoteBranchName, headCommit.getID());
        writeObject(remoteBranchesDir, remoteBranches);
    }

    public static void fetch(String remoteName, String remoteBranchName) {
        Remote remote = Remote.getRemote();
        String remoteDir = remote.get(remoteName);
        // 检查 remoteDir (即 .../.gitlet 目录) 是否存在
        if (!new File(remoteDir).isDirectory()) {
            exitWithError("Remote directory not found.");
        }
        // 直接在 remoteDir (.gitlet) 下查找文件
        File remoteBranchesDir = join(remoteDir, "branches");
        Branches remoteBranches = readObject(remoteBranchesDir, Branches.class);
        if (!remoteBranches.containsBranch(remoteBranchName)) {
            exitWithError("That remote does not have that branch.");
        }
        // 直接在 remoteDir (.gitlet) 下查找 objects/commits 和 objects/blobs
        File remoteCommitsDir = join(remoteDir, "objects", "commits");
        File remoteBlobsDir = join(remoteDir, "objects", "blobs");
        String remoteHeadID = remoteBranches.getCommitID(remoteBranchName);
        File remoteHeadCommitFile = join(remoteCommitsDir, remoteHeadID);
        Commit remoteHeadCommit = readObject(remoteHeadCommitFile, Commit.class);
        // 遍历远程历史，并复制本地没有的对象
        Stack<String> commitStack = new Stack<>();
        commitStack.push(remoteHeadCommit.getID());
        Set<String> visited = new HashSet<>();
        while (!commitStack.isEmpty()) {
            String commitID = commitStack.pop();
            if (commitID == null || visited.contains(commitID)) {
                continue;
            }
            visited.add(commitID);
            File localCommitFile = join(Repository.COMMITS_DIR, commitID);
            if (localCommitFile.exists()) {
                continue;
            }
            File remoteCommitFile = join(remoteCommitsDir, commitID);
            Commit commitToCopy = readObject(remoteCommitFile, Commit.class);
            copyObject(remoteCommitFile, Repository.COMMITS_DIR);
            for (String blobID : commitToCopy.getBlobs().values()) {
                File localBlobFile = join(Repository.BLOBS_DIR, blobID);
                if (!localBlobFile.exists()) {
                    File remoteBlobFile = Utils.join(remoteBlobsDir, blobID);
                    copyObject(remoteBlobFile, Repository.BLOBS_DIR);
                }
            }
            if (commitToCopy.getFirstParentCommitID() != null) {
                commitStack.push(commitToCopy.getFirstParentCommitID());
            }
            if (commitToCopy.getSecondParentCommitID() != null) {
                commitStack.push(commitToCopy.getSecondParentCommitID());
            }
        }
        String localRemoteBranchName = remoteName + "/" + remoteBranchName;
        Branches localBranches = Branches.getBranches();
        localBranches.put(localRemoteBranchName, remoteHeadCommit.getID());
    }

    public static void pull(String remoteName, String remoteBranchName) {
        fetch(remoteName, remoteBranchName);
        merge(remoteName + "/" + remoteBranchName);
    }

}
