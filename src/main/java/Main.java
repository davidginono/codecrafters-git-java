import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.Buffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import org.eclipse.jgit.api.Git;
import org.eclipse.jgit.api.errors.GitAPIException;
import org.eclipse.jgit.api.errors.InvalidRemoteException;
import org.eclipse.jgit.api.errors.TransportException;
import java.util.List;
import java.util.zip.DataFormatException;
import java.util.zip.DeflaterInputStream;
import java.util.zip.DeflaterOutputStream;
import java.util.zip.Inflater; 

public class Main {
  public static void main(String[] args) throws IOException, DataFormatException, NoSuchAlgorithmException{
    // You can use print statements as follows for debugging, they'll be visible when running tests.
    System.err.println("Logs from your program will appear here!");

    // Uncomment this block to pass the first stage
    //
    final String command = args[0];
    
    switch (command) {
      case "init" -> {
        final File root = new File(".git");
        new File(root, "objects").mkdirs();
        new File(root, "refs").mkdirs();
        final File head = new File(root, "HEAD");
    
        try {
          head.createNewFile();
          Files.write(head.toPath(), "ref: refs/heads/main\n".getBytes());
          System.out.println("Initialized git directory");
        } catch (IOException e) {
          throw new RuntimeException(e);
        }
      }
      case "cat-file" ->{
          final String objectHash = args[2];
          final String objectFolder = objectHash.substring(0,2);
          final String objectFile =objectHash.substring(2);
          try {
            byte[] contents = Files.readAllBytes(Paths.get(".git/objects/"+ objectFolder+ "/" + objectFile));
            Inflater inflater = new Inflater();
            inflater.setInput(contents);
            try (ByteArrayOutputStream outputStream = new ByteArrayOutputStream()) {
              byte[] buffer = new byte[1024];

              while(!inflater.finished()){
              int count = inflater.inflate(buffer);
              outputStream.write(buffer, 0, count);
              }

             String decompressedString = outputStream.toString();
             System.out.print(decompressedString.substring(decompressedString.indexOf("\0")+1));

            } catch (DataFormatException e) {
              throw new RuntimeException(e);
            }
          } catch (IOException e) {
            throw new RuntimeException(e);
          }
      }
      case "hash-object" -> {
        String file = args[2];
        try {
            // 1) Reading raw bytes
            byte[] content = Files.readAllBytes(Paths.get("./" + file));
    
            // 2) Building header using byte length, and concatenate as bytes
            String header = "blob " + content.length + "\0";
            byte[] treeHeader = header.getBytes(StandardCharsets.UTF_8);
    
            byte[] full = concatenate(treeHeader, content);
    
            // 3) Hash (SHA-1 for classic Git)
            MessageDigest md = MessageDigest.getInstance("SHA-1");
            byte[] hash = md.digest(full);
    
            // 4) Hex encoding
            StringBuilder builder = new StringBuilder();
            for (byte b : hash) builder.append(String.format("%02x", b));
            String hpath = builder.toString();
    
            // 5) Creating directories
            File dir = new File(".git/objects", hpath.substring(0, 2));
            if (!dir.exists()) dir.mkdirs();
    
            // 6) Writing zlib-compressed object; ensure stream is finished/closed
            File theFile = new File(dir, hpath.substring(2));
            try (FileOutputStream fos = new FileOutputStream(theFile);
                 DeflaterOutputStream dos = new DeflaterOutputStream(fos)) {
                dos.write(full);
                // dos.finish(); // optional; close() will call finish()
            }
    
            System.out.println(hpath);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
    case "ls-tree" -> {
      String flag = args[1];      // should be --name-only
      String sha  = args[2];
  
      try {
          // 1. Read and inflate the object
          byte[] compressed = Files.readAllBytes(
              Paths.get(".git/objects/" + sha.substring(0,2) + "/" + sha.substring(2))
          );
  
          Inflater inflater = new Inflater();
          inflater.setInput(compressed);
  
          ByteArrayOutputStream baos = new ByteArrayOutputStream();
          byte[] buf = new byte[1024];
          while (!inflater.finished()) {
              int n = inflater.inflate(buf);
              baos.write(buf, 0, n);
          }
  
          byte[] decompressed = baos.toByteArray();
  
          // 2. Skip header: "tree <len>\0"
          int idx = 0;
          while (idx < decompressed.length && decompressed[idx] != 0) {
              idx++;
          }
          idx++; // skip the '\0' itself
  
          // 3. Parse entries
          while (idx < decompressed.length) {
              // 3a. Read mode string until space
              int modeStart = idx;
              while (decompressed[idx] != ' ') {
                  idx++;
              }
              // String mode = new String(decompressed, modeStart, idx - modeStart, StandardCharsets.UTF_8);
              idx++; // skip space
  
              // 3b. Read filename until NUL
              int nameStart = idx;
              while (decompressed[idx] != 0) {
                  idx++;
              }
              String fileName = new String(decompressed, nameStart, idx - nameStart, StandardCharsets.UTF_8);
              idx++; // skip the NUL
  
              // 3c. Next 20 bytes = SHA-1 (binary). Skip them.
              idx += 20;
  
              // 3d. Output the filename
              System.out.println(fileName);
          }
  
      } catch (IOException e) {
          throw new RuntimeException(e);
      } catch (DataFormatException e) {
          throw new RuntimeException(e);
      }
  }
  
    case "write-tree" ->{ 
      
        String treeSha = writeTree(new File("."));
        //System.out.println("hello");
        System.out.println(treeSha);
      
        // TODO: handle exception
    }
    case "clone" -> {
      String repoURL = args[1];
      String targetDir = args[2];
      cloneRepo(repoURL, targetDir);
    }
    case "commit-tree"->{
      String treeSha = args[1];
            List<String> parentShas = new ArrayList<>();
            for (int i = 2; i < args.length - 1; i++) {
                if (args[i].equals("-p")) {
                    parentShas.add(args[i + 1]);
                }
            }
            String commitMessage = args[args.length - 1];

            String authorName = "sabya";
            String authorEmail = "sabya@sachi.com";
            String committerName = "Committer Name";
            String committerEmail = "sabya@abcd.com";
            long timestamp = System.currentTimeMillis() / 1000;

            String parentCommitShas = String.join(" ", parentShas);
            String commitContent = String.format("tree %s\n", treeSha);
            if (!parentCommitShas.isEmpty()) {
                commitContent += String.format("parent %s\n", parentCommitShas);
            }
            commitContent += String.format("author %s <%s> %d +0000\n", authorName, authorEmail, timestamp);
            commitContent += String.format("committer %s <%s> %d +0000\n", committerName, committerEmail, timestamp);
            commitContent += "\n" + commitMessage + "\n";

            byte[] commitBytes = commitContent.getBytes(StandardCharsets.UTF_8);
            byte[] header = ("commit " + commitBytes.length + "\0").getBytes(StandardCharsets.UTF_8);
            byte[] commitObject = concatenate(header, commitBytes);
            String commitHash = computeSHA1(commitObject);
            File dir = new File(".git/objects", commitHash.substring(0, 2));
            if (!dir.exists()) dir.mkdirs();
    
            //  Writing zlib-compressed object; ensure stream is finished/closed
            File theFile = new File(dir, commitHash.substring(2));
            try (FileOutputStream fos = new FileOutputStream(theFile);
                 DeflaterOutputStream dos = new DeflaterOutputStream(fos)) {
                dos.write(commitObject);
            }
    

            System.out.println(commitHash);



    }
    
    
      default -> System.out.println("Unknown command: " + command);
    }
  }
  private static void cloneRepo(String repoURL, String targetDir) {
    try {
      Git.cloneRepository().setURI(repoURL).setDirectory(new File(targetDir)).call();
    }
    catch (GitAPIException e) {
      throw new RuntimeException(e);
    }
  }



  public static String writeTree(File dir) throws IOException, NoSuchAlgorithmException{
  File[] files = dir.listFiles((d, name)->!name.equals(".git"));   

  Arrays.sort(files, Comparator.comparing(File::getName)); // Sort!
  

  ByteArrayOutputStream baos = new ByteArrayOutputStream();

  for (File file : files) {
    String mode;
    String name=file.getName();
    String sha;
    
    if(file.isDirectory()){
      mode= "40000";
      sha =writeTree(file);
    }else{
      // 1) Reading raw bytes
      byte[] content = Files.readAllBytes(Paths.get("./" + file));
      
      // 2) Building header using byte length, and concatenate as bytes
      String header = "blob " + content.length + "\0";
      byte[] treeHeader = header.getBytes(StandardCharsets.UTF_8);
      
      byte[] full = new byte[treeHeader.length + content.length];
      System.arraycopy(treeHeader, 0, full, 0, treeHeader.length);
      System.arraycopy(content, 0, full, treeHeader.length, content.length);
 
      // 3) Hash (SHA-1 for classic Git)
      MessageDigest md = MessageDigest.getInstance("SHA-1");
      byte[] hash = md.digest(full);

      // 4) Hex encoding
      StringBuilder builder = new StringBuilder();
      for (byte b : hash) builder.append(String.format("%02x", b));
       sha = builder.toString();

      // 5) Creating directories
      File ndir = new File(".git/objects", sha.substring(0, 2));
      if (!ndir.exists()) ndir.mkdirs();

      // 6) Writing zlib-compressed object; ensure stream is finished/closed
      File theFile = new File(ndir, sha.substring(2));
      try (FileOutputStream fos = new FileOutputStream(theFile);
           DeflaterOutputStream dos = new DeflaterOutputStream(fos)) {
          dos.write(full);
          // dos.finish(); // optional; close() will call finish()
      }
      mode = "100644";

    } 
     
      baos.write((mode +" "+ name).getBytes(StandardCharsets.UTF_8));
      baos.write(0);
      baos.write(hexToByte(sha));
    
  } 

  byte[] raw = baos.toByteArray();
  String treeHeader = "tree " + raw.length + "\0";
  byte[] full = concatenate(treeHeader.getBytes(StandardCharsets.UTF_8), raw);

  String treeSha = computeSHA1(full);  
  String treeDir = ".git/objects/" + treeSha.substring(0, 2);
  String treeFile = treeSha.substring(2);
  new File(treeDir).mkdirs();
  try (FileOutputStream fos = new FileOutputStream(treeDir + "/" + treeFile);
       DeflaterOutputStream dos = new DeflaterOutputStream(fos)) {
      dos.write(full);
  }
    return treeSha;

  }
  public static byte[] hexToByte(String hex){
    byte[] bytes = new byte[hex.length() / 2];
for (int i = 0; i < bytes.length; i++) {
    int index = i * 2;
    int j = Integer.parseInt(hex.substring(index, index + 2), 16);
    bytes[i] = (byte) j;
}
    return bytes;
  }

  private static String computeSHA1(byte[] data) {
    try {

        MessageDigest md = MessageDigest.getInstance("SHA-1");
        byte[] hash = md.digest(data);
        StringBuilder hexString = new StringBuilder();
        for (byte b : hash) {
            hexString.append(String.format("%02x", b));
        }
        return hexString.toString();

    } catch (NoSuchAlgorithmException e) {
        throw new RuntimeException("SHA-1 algorithm not found", e);
  }
 
}
private static byte[] concatenate(byte[] a, byte[] b) {
  byte[] result = new byte[a.length + b.length];
  System.arraycopy(a, 0, result, 0, a.length);
  System.arraycopy(b, 0, result, a.length, b.length);
  return result; 
}
}
