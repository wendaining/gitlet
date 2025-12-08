# Gitlet Design Document

**Name**: Kiriao

先构思一下整体的思路

所有的文件（要用于persistence的）全部放在CWD/.gitlet下面

> 一些容易混淆的点
> 1. 文件内容本身不需要序列化，Java 对象（如 Blob、Commit）需要序列化才能保存。
> 2. `writeObject()`是序列化用的，`readObject()`是反序列化用的。
> 3. **`writeObject` 用来保存 Java 对象（序列化）`writeContents` 用来保存纯文本或二进制内容**

> 2025.10.27
>
> 先参考一下真实的git系统是如何设计的
>
> ```bash
> endaining@wendaining:/mnt/d/alles/cs61a/.git$ ls
> COMMIT_EDITMSG  HEAD       config       hooks  info  objects
> FETCH_HEAD      ORIG_HEAD  description  index  logs  refs
> ```
>
> `HEAD`存放头指针，`cat`一下试试
>
> ```bash
> wendaining@wendaining:/mnt/d/alles/cs61a/.git$ cat HEAD
> ref: refs/heads/main
> ```
>
> 表示`HEAD`文件里面存放的其实是头指针的文件路径
>
> 我们 `cd`到那去看一看
>
> ```bash
> wendaining@wendaining:/mnt/d/alles/cs61a/.git/refs/heads$ cat main
> ee23f3d422f80497698d8efe6d3140b6541903b6
> ```
>
> 这是一个`SHA1`的哈希值。
>
> 这里我们就需要提到git文件设计的另一个要点：所有的对象全部存放在`./.git/objects`文件夹中
>
> 一共3种对象：
>
> - **blobs**: 已保存的文件内容。由于 Gitlet 保存了多个版本的文件，因此单个文件可能对应多个 blob：每个 blob 都会在不同的提交中进行跟踪。
> - **commits**: 日志消息、其他元数据（提交日期、作者等）、树状结构引用以及父提交引用的组合。仓库还维护从分支头到提交引用的映射，以便某些重要的提交具有符号名称。
> - **repository**：一个仓库。
>
> 这里的存放方式是：
>
> - 文件名是这个对象的SHA1哈希值
> - 文件内容是这个对象序列化之后的内容
>
> 所以，我们现在需要分一下设计的思路：
>
> 基础的3种对象：写三个不同的Java Class
>
> 存放这些对象的数据结构的成员、一些基础的成员，处理这些成员的整体的函数：写在Repository类中
>
> 一些大致的思路：
>
> **首先我们在Repository里面存放这三个类的数据结构实际上存放的都是String！**，存的都是序列化的`hashcode()`
>
> 然后存commits显然用一个树形结构，但是merge之后可能会变成一个DAG
>
> 那还是用一个邻接表存图吧
>
> 再想想一些别的头绪。
>
> 先写类的设计，还是先写每个功能的实现？还是先写类的设计吧
>
> 



> 我现在感觉我大概写了Commit类（只有一堆成员，没有方法）和Blob类，然后我就在思考Repository类应该怎么写？我觉得repo里面无非是存一大堆的Commit，然后也不会有对一个repo序列化的需求，所以存这些commit是不需要序列化的。这些commit最后是以一个图的形式存，那我开一个邻接表去存这个图。
>
> 但是我仔细想了想，有几个问题，和我的一些思考：
>
> 1. Git中一个很重要的概念就是add之后文件存到暂存区，commit之后文件存到永驻区（大概是叫这个名字吧）？这个概念如何实现呢？我觉得就是，因为gitlet的add必须指定文件名才能add，所以新建一个关于这个文件的blob？但如果这个文件其实完全没动过呢？？那么我可以和这个位置的文件进行一个SHA1的比对，如果相同，add操作什么也不做，如果不相同，这个时候才需要真的新建一个Blob
> 2. 永驻区如何实现呢？无非就是新建一个commit，然后push到图里面。这里面就需要调用commit的方法了。比如，我把一大堆文件add到暂存区，然后这暂存区里面的文件我都需要全部丢到一个新的Commit里面，然后我还得指定这个Commit的父指针？这个东西咋实现？况且Commit的这个blobs，除了要加入我这次add的，还得包含上次父指针指向的Commit的blobs，而且还得更新同一个文件的blobs，这一系列操作一直比对文件同名的SHA1来实现？好像很复杂，暂时没什么头绪。
> 3. 然后考虑到，父指针的概念其实是基于branch的，对于每一个branch来说都是单向度的链表，父指针就是链表尾节点，这地方就可以模仿链表的操作了，但问题在于我写的又不是链表而是一个有向无环图！这咋办？而且我怎么知道，我当前处于哪个branch上？是不是这个事情就得作为repo的一个成员变量了？
> 4. 我还需要实现rm删除操作，删除操作是指定一个文件名进行删除。如果文件被跟踪那么"stage it for removal"，然后从文件系统中也要删掉，我的理解是暂存区不仅是add文件，还有rm文件？就是有两个操作可以做，然后在构造commit的时候要识别这一点；如果文件还处于暂存状态那么就把它从暂存区移除。
> 5. 我还需要实现log操作，感觉就是对当前所在的branch遍历一遍？不需要输出别的branch的记录？但是对于merge的话spec里面有细说，这个之后可以再解决；global-log操作感觉就是对提交树进行一个拓扑排序然后输出，因为说了不要求有顺序。
> 6. 我还要实现status操作，要把所有情况全部输出，感觉有点复杂，说明这些部分是可以作为repo的成员变量的。
> 7. 我要实现checkout操作，这个可能是最复杂的命令了，主要是命令行上的操作也能分成三种。但是核心感觉还是，取一个特定的Commit，把那个情况的blobs全部覆盖当前的情况，或者只覆盖几个文件，这个也是看情况，到时候分情况。
> 8. 我还要实现branch操作，这个东西的重点我个人感觉在图的操作上。给当前的链表加一个child？但是这个操作对于邻接表来说感觉很简单，重点在于我要把当前的status，切换成我在一个新的branch上工作，后面也要基于此
> 9. 我还要实现rm-branch操作，spec中的描述是"only deleting the pointer assiosiated with this branch"，有点迷，不知道该怎么做
> 10. 我还要实现merge操作，这个感觉也很难，实现起来很复杂，我最后再来想吧。
>
> **修正**：在repo类里面存的commit类也得用String类存！

> 再总结一下我新遇到的几个问题：
>
> 1. 我决定把StagingArea抽离出来建立一个新的class，他的成员是public HashMap<String, String> stagedFiles和public HashSet<String> removedFiles，但是我感觉有一点不太对，对于存入的文件用的是map，建立filename到blobid的映射，但是为什么移除的文件没有这样的映射？换句话说，文件名，和blobid，我到底存哪个合适？
>
>     **答案：自己写一写，就发现怎么样合适了，事实证明，多存点东西总是没错的）**



**总结一下到今天为止的思路（2025/11/3）**

拆分成这么几个类: Repo Head Branches StagingArea Commit Blob

其中Repo为最主要的

Head Branches StagingArea都是在repo里面一次实例化，之后没有别的实例化的类

Commit Blob都是要反反复复用到的类

**所有存在持久化的类，都写一个getXXX(byID)的方法**，会方便很多

剩下的明天继续思考。

**2025.11.4**

首先解决一下下面的问题，我觉得Head Branches StagingArea的getter静态函数**放在repo类里面比较好**，因为可以认为这三个组分是repo类独享的

Blob和Commit类的持久化在何时进行比较合适？	

**Blob和Commit类一经创建之后，应该就无法再被修改了，因为SHA1的缘故**

所以，放在构造函数里面，比较合适。

> **ASK GPT**
>
> 我在想，对于Head Branches StagingArea都是在repo里面一次实例化，之后没有别的实例化的类，只需要在类里面每次进行修改操作之后都持久化就好了吧？ 然后对于Blob和Commit这样的类，因为一经创建因为是用SHA1持久化的缘故，就无法再被修改了，持久化放在构造函数里面比较合适？ 这样我就不需要再repo里面手动维护持久化了？
>
> **GPT ANS**
>
> 没什么问题
>
> **ASK GPT**
>
> 但是你之前和我说推荐在repo的函数里面持久化Commit，那是为什么呢？
>
> **GPT ANS**
>
> 因为之前Head和Branches类没抽离，现在的情况没什么问题

但是我在写StagingArea类的add方法的时候遇到了问题

```Java
// 将文件推入暂存区
public void add(String filename) {
    // 首先在CWD下搜索，是否存在这个文件
    File curFile = Utils.join(Repository.CWD, filename);
    if (!curFile.exists() || !curFile.isFile()) {
        System.out.println("File does not exist.");
        System.exit(0);
    }
    // 存在这个文件，那么到底要不要新建一个Blob还得取决于这个文件到底有没有改动。。但是新建一个Blob检查SHA1的话，因为save在构造函数里面，所以文件一定会被存入，这不对的
    Blob curBlob = new Blob(curFile);
    stagedFiles.put(filename, Utils.sha1(curBlob));
    // ！！！别忘记持久化工作！！！
    save();
}
```

**想到一个方法，检查这个文件是否被改动不一定要用Blob类啊！**，完全可以检查文件的字节流的SHA1是否相等

或者我又想到一个方案，Blob的构造函数里的save()要加一个判断，如果目前的ID对应的文件，存在，就直接不持久化了

感觉第二个方案更好一点。

**和AI交流了几个问题，总结一下**

GPT说，对于Blob类和Commit类，我们认为文件名是SHA1，文件写入的内容是类的序列化，这是正确的。

**但是这个SHA1，不能是`Utils.sha1(this)`，因为这个东西影响因素太多了，我们的期望是只要他内容一样就是一样的，这个方式做不到这一点**

比较好的方式是使用`Utils.sha1(...，这里面放所有内容)`

所以我得对Commit类和Blob类进行这样的一个修改

// 这里push了一次

打算开始写Main里面的各种命令的时候，遇到了一个问题：什么时候实例化Repo。

然后我意识到了一个严重的问题：**说白了 一个repo好像自己也是需要实例化的。。。之前的思维有点问题**

则：repo里面其实也没有非静态变量，也是一堆有的没的方法，**静态的成员全都是一大堆固定的路径罢了！！**

这个地方需要修改一下了。。。感觉要大改。

大改的思路：现在，`Head` `Branches` `StagingArea`都不能在`Repo`类里面实例化了，那我一开始怎么创建这些东西？

一个想法：构造函数和init剥离开来，init()得写到Main里面，先创建好这几个文件再说！

但也不太对，对象肯定是要实例化的，总不能全都是静态方法？

ANS: **在构造函数里面直接新建对象！**

// 这里push一次

2025年11月4日16:10:54：大致做一个小总结：

- repo类，纯纯的静态，里面所有成员和方法都是静态的，不需要任何持久化

- Blob类、Commit类：需要反复持久化，反复建立新文件，新文件在构造函数里面建立，一旦建立则无法修改，文件名是成员变量的SHA1哈希，文件内容是对象的序列化

- StagingArea类、Branches类、Head类：只初始化一次，后面不再调用构造函数，之后每次使用都是调用repo类的静态方法（从文件中反序列化读取），然后调用这个对象的各种方法（不一定是静态）；每次调用有修改的函数都要重新写入文件，文件名就是类名类似，文件内容是对象的序列化

    > Head类其实感觉可以不写入对象的序列化，直接writeContent，写入String curBranch，这样的话changeCurBranch和getCurBranch也可以变成静态方法，整个类都可以变成静态的，这个坑可以之后再填
    >
    > **但是如果整个类都变成静态了的话就感觉和Branches与StagingArea风格差别很大**，我觉得保持一个一致的风格是比较重要的。	
    >
    > 所以还是不改了，为了写法牺牲一点性能也是可以接受的。
    >
    > 况且如果要改的话，也可以多封装几层函数
    >
    > 把getHead方法删掉，然后Head的构造函数改成initHead的初始化函数（新建文件，写入字符串master）
    >
    > getCurBranch什么的都改成静态

2025年11月4日17:44:17：一个需要注意的要点

我之前写的Commit类的getID()方法是这样的：

```java
return Utils.sha1(message, parent, secondParent, blobs, timestamp);
```

但是有个问题：

```java
// Util.sha1()方法节选
for (Object val : vals) {
    if (val instanceof byte[]) {
        md.update((byte[]) val);
    } else if (val instanceof String) {
        md.update(((String) val).getBytes(StandardCharsets.UTF_8));
    } else {
        throw new IllegalArgumentException("improper type to sha1");
    }
}
```

可以看到只支持对String和byte[]类求哈希。

所以修改了一下这个getID()的实现：

```java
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
```

2025年11月4日20:19:19：

TODO: 一个commit意味着：调用一次Commit的构造函数获得一个新的Commit，
现在这个新的Commit直接到了文件目录里面；
然后清空暂存区，然后把这个新的Commit加入提交树，
所谓加入提交树，要先理解提交树是什么
提交树里面只有一个由分支名 -> 这个分支的最新的Commit 的 ID的HashMap
所以我通过Head来获取最新的分支名，然后put到Branches里面就行。



2025-11-04 20:24:31：记录一下为什么我觉得`getCommitID()`方法放在Branches类里面是最好的

因为我觉得getCommitID的含义是获取最新的提交，这个提交就长在提交树上，而提交树就是Branches类

2025-11-04 21:15:02: 一个Java的问题

**每个case并非拥有一个独立的变量作用域！**

2025-11-04 21:29:47：

记录一个思考，我把原本在repo类里面和Head Branches StagingArea有关的静态变量和getter方法全部分配到了这三个对应的类中，只是为了统一性。

2025-11-05 10:17:11：

现在开始构思log和global-log指令

大致格式：

```
===
commit a0da1ea5a15ab613bf9961fd86f010cf74c7ee48
Date: Thu Nov 9 20:00:05 2017 -0800
A commit message.

```

如果有merge过

```
===
commit 3e8bf1d794ca2e9ef8a4007275acf3751c7170ff
Merge: 4975af1 2c1ead1
Date: Sat Nov 11 12:30:00 2017 -0800
Merged development into master.     // 这个是message，不是merge的commit特有的，只是一个平凡的例子

```

从当前branch开始一路往前：我觉得一路迭代就行了。

global-log：感觉是写到现在最简单的一个，直接调用Utils里面的一个方法就结束了。

2025-11-06 13:45:37:
完成了git status命令，各种想法在注释写得很清楚了，但是感觉还是有点赘余，问一问GPT

2025-11-06 19:07:13:

checkout和reset的命令的一个超级坑

> If no branch with that name exists, print `No such branch exists.` If that branch is the current branch, print `No need to checkout the current branch.` If a working file is untracked in the current branch and would be overwritten by the checkout, print `There is an untracked file in the way; delete it, or add and commit it first.` and exit; **perform this check before doing anything else**. Do not change the CWD.

**perform this check before doing anything else**!!!，在循环之前做一个检查，不要一边循环一边检查！这样有可能改了前面，中间出错！







## Classes and Data Structures

### Commit

#### Members

```Java
/** The message of this Commit. */
private String message;
/** The first father of this commit */
private String parent;
/** The second father of this commit, only appears when merge happens */
private String secondParent;
/** storage blob. Key: fileName, Value: the SHA1 hash of a blob */
private TreeMap<String, String> blobs;
```

#### Methods

> 先记录一下思路

### Blob

```Java
public class Blob implements Serializable {
    private String fileName;
    private byte[] content;
    // private String id;
    public Blob(File file) {
        fileName = file.getName();
        content = Utils.readContents(file);
        // id = Utils.sha1(fileName, content);
    }
    public String getFileName() {
        return fileName;
    }
    public byte[] getContent() {
        return content;
    }
}
```




## Algorithms

## Persistence

