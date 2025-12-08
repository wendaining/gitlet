package gitlet;

/** Driver class for Gitlet, a subset of the Git version-control system.
 *  @author Kiriao
 */
public class Main {

    /** Usage: java gitlet.Main ARGS, where ARGS contains
     *  <COMMAND> <OPERAND1> <OPERAND2> ... 
     */
    public static void main(String[] args) {
        if (args.length == 0) {
            Utils.exitWithError("Please enter a command.");
        }
        String firstArg = args[0];

        switch (firstArg) {
            case "init":
                outPutIncorrectOperand(args.length, 1);
                Repository.init();
                break;
            case "add":
                checkGitletDirectoryInitialized();
                outPutIncorrectOperand(args.length, 2);
                Repository.add(args[1]);
                break;
            case "commit":
                checkGitletDirectoryInitialized();
                if (args.length != 2 || args[1].trim().isEmpty()) {
                    Utils.exitWithError("Please enter a commit message.");
                }
                Repository.commit(args[1]);
                break;
            case "rm":
                outPutIncorrectOperand(args.length, 2);
                Repository.rm(args[1]);
                break;
            case "log":
                checkGitletDirectoryInitialized();
                outPutIncorrectOperand(args.length, 1);
                Repository.log();
                break;
            case "global-log":
                checkGitletDirectoryInitialized();
                outPutIncorrectOperand(args.length, 1);
                Repository.globalLog();
                break;
            case "find":
                checkGitletDirectoryInitialized();
                outPutIncorrectOperand(args.length, 2);
                Repository.find(args[1]);
                break;
            case "status":
                checkGitletDirectoryInitialized();
                outPutIncorrectOperand(args.length, 1);
                Repository.status();
                break;
            case "checkout":
                checkGitletDirectoryInitialized();
                // 参数的错误处理在Repo.checkout函数中处理
                Repository.checkout(args);
                break;
            case "branch":
                checkGitletDirectoryInitialized();
                outPutIncorrectOperand(args.length, 2);
                Repository.branch(args[1]);
                break;
            case "rm-branch":
                checkGitletDirectoryInitialized();
                outPutIncorrectOperand(args.length, 2);
                Repository.rmBranch(args[1]);
                break;
            case "reset":
                checkGitletDirectoryInitialized();
                outPutIncorrectOperand(args.length, 2);
                Repository.reset(args[1]);
                break;
            case "merge":
                checkGitletDirectoryInitialized();
                outPutIncorrectOperand(args.length, 2);
                Repository.merge(args[1]);
                break;
            case "add-remote":
                checkGitletDirectoryInitialized();
                outPutIncorrectOperand(args.length, 3);
                Repository.addRemote(args[1], args[2]);
                break;
            case "rm-remote":
                checkGitletDirectoryInitialized();
                outPutIncorrectOperand(args.length, 2);
                Repository.rmRemote(args[1]);
                break;
            case "push":
                checkGitletDirectoryInitialized();
                outPutIncorrectOperand(args.length, 3);
                Repository.push(args[1], args[2]);
                break;
            case "fetch":
                checkGitletDirectoryInitialized();
                outPutIncorrectOperand(args.length, 3);
                Repository.fetch(args[1], args[2]);
                break;
            case "pull":
                checkGitletDirectoryInitialized();
                outPutIncorrectOperand(args.length, 3);
                Repository.pull(args[1], args[2]);
                break;
            default:
                Utils.exitWithError("No command with that name exists.");
                break;
        }
    }

    private static void outPutIncorrectOperand(int len, int rightLen) {
        if (len != rightLen) {
            Utils.exitWithError("Incorrect operands.");
        }
    }
    private static void checkGitletDirectoryInitialized() {
        if (!Repository.GITLET_DIR.exists()) {
            Utils.exitWithError("Not in an initialized Gitlet directory.");
        }
    }
}
