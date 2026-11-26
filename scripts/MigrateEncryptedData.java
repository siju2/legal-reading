import com.example.project.security.DataCipher;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.sql.*;
import java.util.*;

/**
 * 앱을 멈춘 상태에서 실행하는 일회성 데이터 이전 도구입니다.
 * 키·로컬 DB 주소를 먼저 확인하고, 암호화된 복구 사본을 검증한 뒤 허용 목록 열만 암호화합니다.
 * 테이블 구조 변경은 MySQL 특성상 별도 커밋되지만, 실제 값 변경은 한 트랜잭션으로 처리합니다.
 */
public class MigrateEncryptedData {
    static final Map<String,List<String>> FIELDS=new LinkedHashMap<>();
    static {
        // 사용자 기록에 들어 있는 자유 입력 열만 옮깁니다. 목록 밖의 열은 건드리지 않습니다.
        FIELDS.put("legal_notebooks",List.of("title","consultation_summary","consultation_questions","consultation_goal"));
        FIELDS.put("legal_timeline",List.of("title","note"));FIELDS.put("legal_checklist",List.of("label"));
        FIELDS.put("legal_consultation_logs",List.of("answer","next_actions"));
        FIELDS.put("legal_bookmarks",List.of("note"));FIELDS.put("legal_revisions",List.of("snapshot"));
        FIELDS.put("legal_cases",List.of("title","tags","summary","case_number","court","outcome","facts","claims","issue","reasoning","comparison","checklist","excerpt","source_url","law_name","law_url","review_status"));
    }
    static String resolve(String v){var m=java.util.regex.Pattern.compile("\\$\\{([^}:]+)(?::([^}]*))?}").matcher(v);var out=new StringBuffer();while(m.find())m.appendReplacement(out,java.util.regex.Matcher.quoteReplacement(Objects.toString(System.getenv(m.group(1)),Objects.toString(m.group(2),""))));m.appendTail(out);return out.toString();}
    public static void main(String[] args)throws Exception {
        if(args.length!=2)throw new IllegalArgumentException("Usage: PROJECT_ROOT MYSQLDUMP_PATH");
        // 첫 단계: 키와 접속 설정을 읽습니다. 키가 없거나 다른 DB를 가리키면 변환 전에 중단합니다.
        DataCipher.verifyKey();Properties config=new Properties();
        for(String name:List.of("application.properties","application-local.properties")){Path f=Path.of(args[0],"src/main/resources",name);if(Files.exists(f))try(var r=Files.newBufferedReader(f,StandardCharsets.UTF_8)){config.load(r);}}
        Path encryptedRuntime=com.example.project.security.DataCipher.keyPath().toAbsolutePath().getParent().resolve("runtime.properties.enc");
        if(Files.exists(encryptedRuntime))config.load(new java.io.StringReader(new String(com.example.project.security.DataCipher.decryptRuntimeFile(Files.readAllBytes(encryptedRuntime)),StandardCharsets.UTF_8)));
        String url=Objects.toString(System.getenv("SPRING_DATASOURCE_URL"),resolve(config.getProperty("spring.datasource.url")));
        if(!url.startsWith("jdbc:mysql://localhost:3306/project?"))throw new IllegalArgumentException("Offline migration is restricted to the configured local project database");
        String user=Objects.toString(System.getenv("SPRING_DATASOURCE_USERNAME"),resolve(config.getProperty("spring.datasource.username","project_app")));
        String password=Objects.toString(System.getenv("SPRING_DATASOURCE_PASSWORD"),resolve(config.getProperty("spring.datasource.password","")));
        Path secretDir=DataCipher.keyPath().toAbsolutePath().getParent();
        Path defaults=Files.createTempFile(secretDir,"dump-", ".cnf");
        Path backup=secretDir.resolve("database-before-encryption-"+System.currentTimeMillis()+".sql.enc");
        try {
            // 둘째 단계: DB를 바꾸기 전에 전체 복구용 덤프를 만들고 암호화된 파일을 다시 열어 정상 여부를 검사합니다.
            // mysqldump 비밀번호는 명령행 대신 임시 설정 파일로 전달하고, 파일은 바로 지웁니다.
            Files.writeString(defaults,"[client]\nhost=localhost\nport=3306\nuser=\""+escape(user)+"\"\npassword=\""+escape(password)+"\"\ndefault-character-set=utf8mb4\n",StandardCharsets.UTF_8);
            Process process=new ProcessBuilder(args[1],"--defaults-extra-file="+defaults,"--single-transaction","--skip-lock-tables","--no-tablespaces","--hex-blob","project").redirectError(ProcessBuilder.Redirect.DISCARD).start();
            byte[] sql=process.getInputStream().readAllBytes();
            if(process.waitFor()!=0||sql.length==0)throw new IllegalStateException("SQL snapshot failed; database has not been changed");
            Files.write(backup,DataCipher.encryptFile(sql),StandardOpenOption.CREATE_NEW);
            if(!Arrays.equals(sql,DataCipher.decryptFile(Files.readAllBytes(backup))))throw new IllegalStateException("Encrypted snapshot verification failed");
        }finally{Files.deleteIfExists(defaults);}
        Properties auth=new Properties();auth.setProperty("user",user);auth.setProperty("password",password);
        try(Connection c=DriverManager.getConnection(url,auth)){
            // 셋째 단계: 암호문은 원문보다 길어질 수 있어 열을 먼저 넓힙니다. MySQL의 ALTER TABLE은 값 변경 트랜잭션으로 되돌릴 수 없습니다.
            for(var entry:FIELDS.entrySet())for(String column:entry.getValue()){
                boolean required;try(var r=c.getMetaData().getColumns(c.getCatalog(),null,entry.getKey(),column)){if(!r.next())throw new IllegalStateException("Column missing");required=r.getInt("NULLABLE")==DatabaseMetaData.columnNoNulls;}
                try(var s=c.createStatement()){s.executeUpdate("ALTER TABLE `"+entry.getKey()+"` MODIFY `"+column+"` LONGTEXT "+(required?"NOT NULL":"NULL"));}
            }
            c.setAutoCommit(false);
            try {
                // 넷째 단계: 허용 목록의 열만 읽어 암호화합니다. 이미 암호화된 값은 복호화 검증만 하고 다시 싸지 않습니다.
                // 모든 행을 한 트랜잭션으로 묶어 중간 오류가 나면 값 변경을 전부 되돌립니다.
                for(var entry:FIELDS.entrySet()){
                    String table=entry.getKey();var fields=entry.getValue();var rows=new ArrayList<Map<String,Object>>();
                    try(var s=c.createStatement();var r=s.executeQuery("SELECT id,"+String.join(",",fields)+" FROM "+table)){
                        while(r.next()){var row=new LinkedHashMap<String,Object>();row.put("id",r.getObject("id"));for(String col:fields)row.put(col,r.getString(col));rows.add(row);}
                    }
                    String update="UPDATE "+table+" SET "+String.join(",",fields.stream().map(f->f+"=?").toList())+" WHERE id=?";
                    for(var row:rows){try(var s=c.prepareStatement(update)){int i=1;for(String col:fields){String old=(String)row.get(col);String encrypted;
                                if(DataCipher.isEncryptedText(old)){DataCipher.decryptText(old);encrypted=old;}
                                else {encrypted=DataCipher.encryptText(old);if(!Objects.equals(old,DataCipher.decryptText(encrypted)))throw new IllegalStateException("Round-trip failed");}
                                s.setString(i++,encrypted);
                            }s.setObject(i,row.get("id"));s.executeUpdate();}}
                    System.out.println("Encrypted "+table+": "+rows.size()+" rows");
                }
                c.commit();System.out.println("Migration committed. Encrypted SQL recovery snapshot: "+backup.getFileName());
            }catch(Exception e){c.rollback();throw e;}
        }catch(SQLException e){System.out.println("Migration failed; SQLState="+e.getSQLState()+", code="+e.getErrorCode());System.exit(2);}
    }
    static String escape(String value){return value.replace("\\","\\\\").replace("\"","\\\"").replace("\n","\\n").replace("\r","\\r");}
}
