package gitlet;

import java.io.File;
import java.io.IOException;
import java.io.Serializable;
import java.util.*;


public class StagingArea implements Serializable {
    /**
     * filename -> blob id
     */
    private TreeMap<String, String> stagedFiles;
    /**
     * files staged for removal
     */
    private TreeSet<String> removedFiles;

    public static final File DIR = Utils.join(Repository.GITLET_DIR, "staging_area");

    // 对于一个暂存区，我想要获取的信息有什么？
    // 所有添加进来的文件，所有等待被removal的文件
    // “如果文件被跟踪那么"stage it for removal"，然后从文件系统中也要删掉，
    // 我的理解是暂存区不仅是add文件，还有rm文件？就是有两个操作可以做，然后在构造commit的时候要识别这一点；如果文件还处于暂存状态那么就把它从暂存区移除”

    // 我先考虑我在新建一个commit的时候，我要做的事情是：把父节点的所有blobs推进去，然后把暂存区所有加入的blobs推进去
    // 在这个过程中，如果要推入的blob是in removal==true的，我就不添加

    // constructor
    public StagingArea() {
        stagedFiles = new TreeMap<>();
        removedFiles = new TreeSet<>();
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
        // 持久化的操作：取这个类，序列化之后写入文件中
        Utils.writeObject(DIR, this);
    }

    // 将文件推入暂存区
    public void add(String filename) {
        // 首先在CWD下搜索，是否存在这个文件
        File curFile = Utils.join(Repository.CWD, filename);
        if (!curFile.exists() || !curFile.isFile()) {
            Utils.exitWithError("File does not exist.");
        }
        // 存在这个文件，那么到底要不要新建一个Blob还得取决于这个文件到底有没有改动
        // 判断文件有没有被改动的依据：blobID是否一致
        Commit headCommit = Branches.getHeadCommit();
        Blob curBlob = new Blob(curFile);
        String curBlobId = curBlob.getID();
        // 如果文件在HEAD commit中存在，且内容相同 -> 不暂存（并移除旧的暂存）
        if (headCommit.hasFile(filename) && headCommit.getBlobID(filename).equals(curBlobId)) {
            stagedFiles.remove(filename);
        } else { // 否则，说明文件被修改或新增
            stagedFiles.put(filename, curBlobId);
        }
        removedFiles.remove(filename);
        save();
    }

    public void rm(String filename) {
        File curFile = Utils.join(Repository.CWD, filename);
        // 要求现在头指针指向的commit，但是头指针的文件内容是branch名
        Commit headCommit = Branches.getHeadCommit();
        if (stagedFiles.containsKey(filename)) {
            // 如果文件当前处于待添加状态，则取消暂存该文件
            stagedFiles.remove(filename);
        } else if (headCommit.hasFile(filename)) {
            // 如果文件被HEAD commit(当前提交)给追踪了，把他加入removal中，然后在文件系统中删除掉他
            removedFiles.add(filename);
            // 如果用户尚未删除该文件，则将其从工作目录中移除
            if (curFile.exists()) {
                curFile.delete();
            }
            // 除非该文件在当前提交中被跟踪，否则不删除该文件
        } else {
            // 如果文件既没有被存入暂存区也没有被HEAD COMMIT追踪，报错
            Utils.exitWithError("No reason to remove the file.");
        }
        // 维护持久化
        save();
    }

    public void clear() {
        stagedFiles.clear();
        removedFiles.clear();
        save();
    }

    public boolean isEmpty() {
        return stagedFiles.isEmpty() && removedFiles.isEmpty();
    }

    public TreeMap<String, String> getStagedFiles() {
        return stagedFiles;
    }

    public boolean isInRemoval(String key) {
        return removedFiles.contains(key);
    }

    public static StagingArea getStagingArea() {
        return Utils.readObject(DIR, StagingArea.class);
    }

    private void printStagedFiles() {
        System.out.println("=== Staged Files ===");
        for (String filename : stagedFiles.keySet()) {
            System.out.println(filename);
        }
        // 最后记得打印一个空行
        System.out.println();
    }

    private void printRemoveFiles() {
        System.out.println("=== Removed Files ===");
        for (String filename : removedFiles) {
            System.out.println(filename);
        }
        // 最后记得打印一个空行
        System.out.println();
    }

    private void printModifiedButNotStagedForCommit() {
        System.out.println("=== Modifications Not Staged For Commit ===");
        /** 满足以下条件就是"modified but not staged":
         * 1. 被当前最新Commit跟踪，然后在CWD中被修改了，但是还没有add
         * 2. 已经被add了，但是add之后又改了
         * 3. 已经被add了，但是现在被删除了（CWD中已经不存在这个文件了）
         * 4. 被当前最新Commit跟踪，目前还没被add/rm过，但是现在被删除了（CWD中消失了）
         * */
        ArrayList<String> filenames = new ArrayList<>();
        Commit headCommit = Branches.getHeadCommit();
        // 遍历被当前最新Commit跟踪的元素（情况1和4）
        for (Map.Entry<String, String> entry : headCommit.getBlobs().entrySet()) {
            String filename = entry.getKey();
            // 找到CWD下的这个文件
            File curFile = Utils.join(Repository.CWD, filename);
            // 如果已经在 removedFiles 里，不属于 modified，不输出
            if (isInRemoval(filename)) {
                continue;
            }
            // 第4种情况：被跟踪但文件在CWD中不存在
            if (!curFile.exists()) {
                filenames.add(filename + " (deleted)");
                continue;
            }
            // 这里需要了解blobID的计算法：Utils.sha1(filename, content);
            String blobID = entry.getValue();
            // 这里不冒昧新建一个blob，因为新建blob必然引入持久化
            byte[] curFileContent = Utils.readContents(curFile);
            String curFileBlobID = Utils.sha1(filename, curFileContent);
            // 这里就是第1种情况所描述的：在CWD中被修改 && 还没有add
            if (!curFileBlobID.equals(blobID) && !stagedFiles.containsKey(filename)) {
                // 这里有个问题需要解决：最后打印出来要记录到底是modified还是deleted
                // 但是这个会影响到文件名的字典序 吗？ 真的会吗？ 好像是不会的，直接加就行了
                filenames.add(filename + " (modified)");
            }
        }
        // 遍历当前被add的元素（情况2和3）
        for (Map.Entry<String, String> entry : stagedFiles.entrySet()) {
            String filename = entry.getKey();
            File curFile = Utils.join(Repository.CWD, filename);
            if (isInRemoval(filename)) {
                continue;
            }
            // 情况3：被add过，但是之后被删了
            if (!curFile.exists()) {
                filenames.add(filename + " (deleted)");
                continue;
            }
            // 情况4：接下来判断有没有被修改，其实逻辑和上面基本一致
            String blobID = entry.getValue();
            byte[] curFileContent = Utils.readContents(curFile);
            String curFileBlobID = Utils.sha1(filename, curFileContent);
            if (!curFileBlobID.equals(blobID)) {
                filenames.add(filename + " (modified)");
            }
        }
        java.util.Collections.sort(filenames);
        for (String filename : filenames) {
            System.out.println(filename);
        }
        // 最后记得打印一个空行
        System.out.println();
        // 4.打印工作区中存在但既未暂存待添加也未跟踪的文件 (Untracked files)
        System.out.println("=== Untracked Files ===");
        List<String> cwdFiles = Utils.plainFilenamesIn(Repository.CWD);
        java.util.Collections.sort(cwdFiles);
        for (String filename : cwdFiles) {
            if (!stagedFiles.containsKey(filename) && !headCommit.hasFile(filename)) {
                System.out.println(filename);
            }
        }
        // 最后记得打印一个空行
        System.out.println();
    }

    // 打印暂存区
    public void printStagingArea() {
        // 1. 打印所有在stagedFiles里面的文件名，按照字典序
        printStagedFiles();
        // 2. 打印所有被移除的文件名，按照字典序
        printRemoveFiles();
        // 3. 打印工作区(CWD)中 已修改但未暂存(add/rm)的文件名 (modified but not staged for commit)
        printModifiedButNotStagedForCommit();
    }

}
