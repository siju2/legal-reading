import com.example.project.security.DataCipher;
import java.nio.file.*;
public class SecureFileTool {
    public static void main(String[] args)throws Exception {
        if(args.length!=3||!java.util.Set.of("encrypt","decrypt","encrypt-runtime","decrypt-runtime").contains(args[0]))throw new IllegalArgumentException("Usage: encrypt|decrypt|encrypt-runtime|decrypt-runtime INPUT OUTPUT");
        Path input=Path.of(args[1]),output=Path.of(args[2]);
        byte[] bytes=Files.readAllBytes(input);
        byte[] result=switch(args[0]){
            case "encrypt" -> DataCipher.encryptFile(bytes);
            case "decrypt" -> DataCipher.decryptFile(bytes);
            case "encrypt-runtime" -> DataCipher.encryptRuntimeFile(bytes);
            case "decrypt-runtime" -> DataCipher.decryptRuntimeFile(bytes);
            default -> throw new IllegalArgumentException("Unsupported operation");
        };
        Files.write(output,result,StandardOpenOption.CREATE_NEW);
        System.out.println("Completed: "+output.getFileName());
    }
}
