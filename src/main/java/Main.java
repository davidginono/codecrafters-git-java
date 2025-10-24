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
import java.util.zip.DataFormatException;
import java.util.zip.DeflaterInputStream;
import java.util.zip.DeflaterOutputStream;
import java.util.zip.Inflater; 

public class Main {
  public static void main(String[] args) throws IOException, DataFormatException{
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
            byte[] headerBytes = header.getBytes(StandardCharsets.UTF_8);
    
            byte[] full = new byte[headerBytes.length + content.length];
            System.arraycopy(headerBytes, 0, full, 0, headerBytes.length);
            System.arraycopy(content, 0, full, headerBytes.length, content.length);
    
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
    case "ls-tree" ->{
      String sha = args[2];
      try {
        byte[] contents = Files.readAllBytes(Paths.get(".git/objects/"+sha.substring(0,2)+"/"+sha.substring(2)));
        Inflater inflater = new Inflater();
        inflater.setInput(contents);
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
          byte[] b = new byte[1024];
          while(!inflater.finished()){
            int size =inflater.inflate(b);
            baos.write(b,0,size);
          }
          String[] decom = baos.toString().split("\0");
          for(int n =0; n< decom.length; n++){
            if(n>=1){
              String[] sub = decom[n].split(" ");
              if (sub.length<2) {
                break;
              } else {
                String fileName =sub[1];
                System.out.println(fileName);
              }
            }
          }

        } catch (IOException e) {
          // TODO: handle exception
        }
      } catch (FileNotFoundException e) {
        // TODO: handle exception
      }
    }
    
      default -> System.out.println("Unknown command: " + command);
    }
  }
}
