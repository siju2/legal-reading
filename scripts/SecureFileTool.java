import com.example.project.security.DataCipher;
import java.nio.file.*;
public class SecureFileTool {
    public static void main(String[] args)throws Exception {
        if(args.length!=3||!java.util.Set.of("encrypt","decrypt","encrypt-runtime","decrypt-runtime").contains(args[0]))throw new IllegalArgumentException("Usage: encrypt|decrypt|encrypt-runtime|decrypt-runtime INPUT OUTPUT");
        Path input=Path.of(args[1]),output=Path.of(args[2]);
        // 입력 파일을 메모리에서 읽고, 선택한 용도에 맞는 전용 암호화 키를 사용합니다.
        byte[] bytes=Files.readAllBytes(input);
        byte[] result=switch(args[0]){
            case "encrypt" -> DataCipher.encryptFile(bytes);
            case "decrypt" -> DataCipher.decryptFile(bytes);
            case "encrypt-runtime" -> DataCipher.encryptRuntimeFile(bytes);
            case "decrypt-runtime" -> DataCipher.decryptRuntimeFile(bytes);
            default -> throw new IllegalArgumentException("Unsupported operation");
        };
        // CREATE_NEW는 같은 이름의 기존 결과를 덮어쓰지 않게 합니다.
        Files.write(output,result,StandardOpenOption.CREATE_NEW);
        System.out.println("Completed: "+output.getFileName());
    }
}
