import com.sun.net.httpserver.*;
import java.io.*;
import java.net.*;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;

public class StudyPlanner {
    static final Path DIR = Paths.get("data");
    static final Path TASKS = DIR.resolve("tasks.txt"), EXAMS = DIR.resolve("exams.txt"), NOTES = DIR.resolve("notes.txt");
    static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(15)).build();

    static class Task {
        String id, title, subject, date, priority; boolean done;
        Task(String id,String title,String subject,String date,String priority,boolean done){this.id=id;this.title=title;this.subject=subject;this.date=date;this.priority=priority;this.done=done;}
        String json(){return "{\"id\":"+q(id)+",\"title\":"+q(title)+",\"subject\":"+q(subject)+",\"date\":"+q(date)+",\"priority\":"+q(priority)+",\"done\":"+done+"}";}
    }
    static class Exam {
        String id,subject,date,venue;
        Exam(String id,String subject,String date,String venue){this.id=id;this.subject=subject;this.date=date;this.venue=venue;}
        String json(){return "{\"id\":"+q(id)+",\"subject\":"+q(subject)+",\"date\":"+q(date)+",\"venue\":"+q(venue)+"}";}
    }

    public static void main(String[] args) throws Exception {
        Files.createDirectories(DIR);
        for(Path p:List.of(TASKS,EXAMS,NOTES)) if(!Files.exists(p)) Files.createFile(p);
        int port=Integer.parseInt(System.getenv().getOrDefault("PORT","8080"));
        HttpServer server=HttpServer.create(new InetSocketAddress("0.0.0.0",port),0);
        server.createContext("/",StudyPlanner::handle);
        server.setExecutor(Executors.newFixedThreadPool(12));
        server.start();
        System.out.println("StudyBloom running on port "+port);
    }

    static void handle(HttpExchange x) throws IOException {
        try {
            String path=x.getRequestURI().getPath(), method=x.getRequestMethod();
            if(path.equals("/api/health")){json(x,200,"{\"status\":\"ok\",\"app\":\"StudyBloom\"}");return;}
            if(path.equals("/api/tasks")&&method.equals("GET")){json(x,200,taskJson());return;}
            if(path.equals("/api/tasks")&&method.equals("POST")){
                Map<String,String> v=params(body(x));String title=v.getOrDefault("title","").trim(),subject=v.getOrDefault("subject","").trim();
                if(title.isEmpty()||subject.isEmpty()){json(x,400,"{\"error\":\"Enter a task title and subject.\"}");return;}
                List<Task> list=readTasks();Task t=new Task(UUID.randomUUID().toString(),title,subject,v.getOrDefault("date",""),v.getOrDefault("priority","Medium"),false);list.add(t);saveTasks(list);json(x,201,t.json());return;
            }
            if(path.equals("/api/tasks/toggle")&&method.equals("POST")){String id=params(body(x)).getOrDefault("id","");List<Task> l=readTasks();for(Task t:l)if(t.id.equals(id))t.done=!t.done;saveTasks(l);json(x,200,taskJson());return;}
            if(path.equals("/api/tasks/delete")&&method.equals("POST")){String id=params(body(x)).getOrDefault("id","");List<Task> l=readTasks();l.removeIf(t->t.id.equals(id));saveTasks(l);json(x,200,"{\"ok\":true}");return;}
            if(path.equals("/api/exams")&&method.equals("GET")){json(x,200,examJson());return;}
            if(path.equals("/api/exams")&&method.equals("POST")){Map<String,String> v=params(body(x));String subject=v.getOrDefault("subject","").trim(),date=v.getOrDefault("date","");if(subject.isEmpty()||date.isEmpty()){json(x,400,"{\"error\":\"Enter an exam subject and date.\"}");return;}List<Exam> l=readExams();Exam e=new Exam(UUID.randomUUID().toString(),subject,date,v.getOrDefault("venue",""));l.add(e);saveExams(l);json(x,201,e.json());return;}
            if(path.equals("/api/exams/delete")&&method.equals("POST")){String id=params(body(x)).getOrDefault("id","");List<Exam> l=readExams();l.removeIf(e->e.id.equals(id));saveExams(l);json(x,200,"{\"ok\":true}");return;}
            if(path.equals("/api/notes")&&method.equals("GET")){json(x,200,"{\"notes\":"+q(Files.readString(NOTES))+"}");return;}
            if(path.equals("/api/notes")&&method.equals("POST")){Files.writeString(NOTES,params(body(x)).getOrDefault("notes",""));json(x,200,"{\"ok\":true}");return;}
            if(path.equals("/api/ai/status")){boolean enabled=!env("OPENAI_API_KEY","").isBlank();json(x,200,"{\"enabled\":"+enabled+",\"offline\":true,\"provider\":\"OpenAI\"}");return;}
            if(path.equals("/api/ai/chat")&&method.equals("POST")){Map<String,String> v=params(body(x));String message=v.getOrDefault("message","").trim(),context=v.getOrDefault("context","");if(message.isEmpty()){json(x,400,"{\"error\":\"Please enter a question.\"}");return;}String prompt="Student context (may be empty): "+limit(context,5000)+"\\n\\nStudent question: "+limit(message,3000);String answer=env("OPENAI_API_KEY","").isBlank()?offlineStudyReply(message,context):askAI(prompt,"You are StudyBloom AI, a supportive study coach for school and college students. Give practical, age-appropriate, accurate study guidance. Help prioritize topics, make realistic schedules, explain concepts simply, and recommend reputable learning materials. Never claim to have checked a student's syllabus unless provided. When recommending resources, prefer official documentation, textbooks, and reputable free learning sites; include full URLs only when confident. Be honest about uncertainty and keep answers structured and concise.");json(x,200,"{\"reply\":"+q(answer)+"}");return;}
            if(path.equals("/api/ai/quiz")&&method.equals("POST")){Map<String,String> v=params(body(x));String subject=v.getOrDefault("subject","General studies").trim(),topic=v.getOrDefault("topic","important fundamentals").trim(),level=v.getOrDefault("level","Beginner");String answer;if(env("OPENAI_API_KEY","").isBlank()) answer=offlineQuiz(subject,topic,level); else {String prompt="Create a short practice quiz for a student. Subject: "+limit(subject,100)+". Topic: "+limit(topic,180)+". Level: "+limit(level,40)+". Make exactly 5 multiple-choice questions, each with A-D options, then give the answer key with one-sentence explanations. Ensure facts are correct. Format in readable plain text; do not use a markdown table.";answer=askAI(prompt,"You are an educational quiz writer. Write clear, fair questions for a student. Avoid trick questions and explain the answers.");}json(x,200,"{\"quiz\":"+q(answer)+"}");return;}
            if(path.equals("/") )path="/index.html";
            Path root=Paths.get("web").toAbsolutePath().normalize(), file=root.resolve(path.substring(1)).normalize();
            if(!file.startsWith(root)||!Files.exists(file)||Files.isDirectory(file)){send(x,404,"Not found","text/plain; charset=utf-8");return;}
            String type=path.endsWith(".css")?"text/css":path.endsWith(".js")?"application/javascript":path.endsWith(".svg")?"image/svg+xml":"text/html";
            byte[] data=Files.readAllBytes(file);x.getResponseHeaders().set("Content-Type",type+"; charset=utf-8");x.getResponseHeaders().set("X-Content-Type-Options","nosniff");x.sendResponseHeaders(200,data.length);try(OutputStream out=x.getResponseBody()){out.write(data);}        
        } catch(AIException e){json(x,e.status,"{\"error\":"+q(e.getMessage())+"}");}
        catch(Exception e){e.printStackTrace();json(x,500,"{\"error\":\"The server could not complete that request. Please try again.\"}");}
    }


    // Offline study tools keep the application usable without a paid AI API.
    static String offlineStudyReply(String message,String context){
        String m=message.toLowerCase(Locale.ROOT);
        String intro="Offline Study Assistant (built-in mode):\n\n";
        if(m.contains("timetable")||m.contains("schedule")||m.contains("plan")) return intro+"Try this simple plan: 1) List the topics you need to finish. 2) Start with the nearest exam or hardest topic. 3) Study in 25-minute focus blocks with 5-minute breaks. 4) Keep one block for practice questions and one for revision. 5) Review your progress at the end of the day. Use the Automatic Timetable Generator on this page to create a subject-wise plan.";
        if(m.contains("exam")||m.contains("revision")||m.contains("prepare")) return intro+"For exam preparation, divide each subject into small topics. First understand the concept, then close your notes and recall it from memory. Solve practice questions, check mistakes, and revisit difficult topics the next day. Avoid trying to study everything in one sitting.";
        if(m.contains("focus")||m.contains("concentrat")||m.contains("procrastinat")) return intro+"Choose one small task that can be completed in 20–25 minutes. Put distractions away, start the Focus Timer, and work only on that task. After the timer, take a short break and decide the next step. Starting small is better than waiting for perfect motivation.";
        if(m.contains("stress")||m.contains("overwhelm")||m.contains("tired")) return intro+"Pause and make the next step smaller. Write down only the top two priorities for today, take a short break, drink water, and begin with the easiest useful action. A realistic plan with rest is more effective than an overloaded schedule.";
        if(m.contains("java")||m.contains("programming")||m.contains("code")) return intro+"A useful programming routine is: read one concept, type a small example yourself, run it, change one part, and explain the output in your own words. Practise arrays, loops, methods, classes and problem-solving in increasing difficulty. Use the Learning Resources Library for official documentation.";
        return intro+"I can help you organize your study routine. Tell me the subject, topic, exam date, and how much time you have today. A good starting method is: learn one small concept, practise it without looking at notes, check your mistakes, and revise it again tomorrow. This offline mode uses built-in study guidance, not live AI.";
    }
    static String offlineQuiz(String subject,String topic,String level){
        String s=limit(subject,100),t=limit(topic,180),l=limit(level,40);
        return "OFFLINE PRACTICE QUIZ\nSubject: "+s+" | Topic: "+t+" | Level: "+l+"\n\nThis is a study-skills practice set because live AI is not connected. Use your textbook or notes for topic-specific questions.\n\n1. What is the best first step when learning a new topic?\nA. Memorize every line immediately\nB. Understand the main idea and key terms\nC. Skip examples\nD. Read without checking understanding\n\n2. Which method best checks whether you understand "+t+"?\nA. Re-read only\nB. Highlight every sentence\nC. Explain the idea in your own words and solve an example\nD. Avoid practice\n\n3. What should you do after making a mistake in practice?\nA. Ignore it\nB. Find why it happened and try a similar question\nC. Stop studying the subject\nD. Memorize the wrong answer\n\n4. Which is a useful revision method for "+s+"?\nA. Spaced revision and active recall\nB. Studying everything only once\nC. Avoiding questions\nD. Reading while distracted\n\n5. How can you make progress on a difficult topic?\nA. Break it into smaller parts and practise each part\nB. Leave it until the last minute\nC. Study without breaks for hours\nD. Skip the basics\n\nANSWER KEY\n1. B — Understanding the main idea builds a foundation.\n2. C — Explaining and applying a concept checks understanding.\n3. B — Reviewing mistakes helps you learn from them.\n4. A — Active recall and spaced revision support retention.\n5. A — Smaller steps make difficult material manageable.\n\nNote: Add an API key later if you want the quiz to generate subject-specific questions.";
    }

    static String askAI(String userPrompt,String systemPrompt) throws AIException {
        String key=env("OPENAI_API_KEY","");if(key.isBlank())throw new AIException(503,"AI is not connected yet. Add OPENAI_API_KEY in Render Environment, or set it locally before starting the app.");
        String endpoint=env("OPENAI_API_URL","https://api.openai.com/v1/chat/completions"),model=env("OPENAI_MODEL","gpt-4o-mini");
        String payload="{\"model\":"+q(model)+",\"messages\":[{\"role\":\"system\",\"content\":"+q(systemPrompt)+"},{\"role\":\"user\",\"content\":"+q(userPrompt)+"}],\"temperature\":0.5,\"max_tokens\":900}";
        try {
            HttpRequest req=HttpRequest.newBuilder(URI.create(endpoint)).timeout(Duration.ofSeconds(55)).header("Content-Type","application/json").header("Authorization","Bearer "+key).POST(HttpRequest.BodyPublishers.ofString(payload,StandardCharsets.UTF_8)).build();
            HttpResponse<String> response=HTTP.send(req,HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if(response.statusCode()<200||response.statusCode()>=300){String detail=extractJsonString(response.body(),"message");if(detail.isBlank())detail="AI provider returned HTTP "+response.statusCode();throw new AIException(502,limit(detail,450));}
            String content=extractCompletionContent(response.body());if(content.isBlank())throw new AIException(502,"The AI service returned an empty response. Please try again.");return content;
        }catch(AIException e){throw e;}catch(InterruptedException e){Thread.currentThread().interrupt();throw new AIException(502,"The AI request was interrupted. Please try again.");}catch(Exception e){throw new AIException(502,"Could not reach the AI service. Check the API settings and try again.");}
    }
    static class AIException extends Exception {int status;AIException(int s,String m){super(m);status=s;}}
    static String extractCompletionContent(String json){int c=json.indexOf("\"content\"");if(c<0)return "";return readJsonString(json,json.indexOf(':',c)+1);}
    static String extractJsonString(String json,String key){int i=json.indexOf("\""+key+"\"");return i<0?"":readJsonString(json,json.indexOf(':',i)+1);}
    static String readJsonString(String s,int i){while(i<s.length()&&Character.isWhitespace(s.charAt(i)))i++;if(i>=s.length()||s.charAt(i)!='"')return "";StringBuilder b=new StringBuilder();boolean esc=false;for(i++;i<s.length();i++){char c=s.charAt(i);if(esc){switch(c){case 'n':b.append('\n');break;case 'r':b.append('\r');break;case 't':b.append('\t');break;case 'b':b.append('\b');break;case 'f':b.append('\f');break;case 'u':if(i+4<s.length()){try{b.append((char)Integer.parseInt(s.substring(i+1,i+5),16));i+=4;}catch(Exception ignored){}}break;default:b.append(c);}esc=false;}else if(c=='\\')esc=true;else if(c=='"')break;else b.append(c);}return b.toString();}

    static List<Task> readTasks() throws IOException {List<Task> out=new ArrayList<>();for(String line:Files.readAllLines(TASKS)){String[] a=line.split("\\|",-1);if(a.length==6)try{out.add(new Task(dec(a[0]),dec(a[1]),dec(a[2]),dec(a[3]),dec(a[4]),Boolean.parseBoolean(a[5])));}catch(Exception ignored){}}return out;}
    static void saveTasks(List<Task> list)throws IOException{List<String> out=new ArrayList<>();for(Task t:list)out.add(enc(t.id)+"|"+enc(t.title)+"|"+enc(t.subject)+"|"+enc(t.date)+"|"+enc(t.priority)+"|"+t.done);Files.write(TASKS,out);}
    static List<Exam> readExams()throws IOException{List<Exam> out=new ArrayList<>();for(String line:Files.readAllLines(EXAMS)){String[] a=line.split("\\|",-1);if(a.length==4)try{out.add(new Exam(dec(a[0]),dec(a[1]),dec(a[2]),dec(a[3])));}catch(Exception ignored){}}return out;}
    static void saveExams(List<Exam> list)throws IOException{List<String> out=new ArrayList<>();for(Exam e:list)out.add(enc(e.id)+"|"+enc(e.subject)+"|"+enc(e.date)+"|"+enc(e.venue));Files.write(EXAMS,out);}
    static String taskJson()throws IOException{StringJoiner j=new StringJoiner(",","[","]");for(Task t:readTasks())j.add(t.json());return j.toString();}
    static String examJson()throws IOException{StringJoiner j=new StringJoiner(",","[","]");for(Exam e:readExams())j.add(e.json());return j.toString();}
    static String body(HttpExchange x)throws IOException{byte[] b=x.getRequestBody().readNBytes(100_000);return new String(b,StandardCharsets.UTF_8);}
    static Map<String,String> params(String s){Map<String,String> m=new HashMap<>();for(String part:s.split("&")){if(part.isEmpty())continue;String[] a=part.split("=",2);try{m.put(URLDecoder.decode(a[0],StandardCharsets.UTF_8),a.length>1?URLDecoder.decode(a[1],StandardCharsets.UTF_8):"");}catch(Exception ignored){}}return m;}
    static String enc(String s){return Base64.getUrlEncoder().withoutPadding().encodeToString(s.getBytes(StandardCharsets.UTF_8));}
    static String dec(String s){return new String(Base64.getUrlDecoder().decode(s),StandardCharsets.UTF_8);}
    static String q(String s){if(s==null)s="";StringBuilder b=new StringBuilder("\"");for(char c:s.toCharArray()){switch(c){case '"':b.append("\\\"");break;case '\\':b.append("\\\\");break;case '\n':b.append("\\n");break;case '\r':b.append("\\r");break;case '\t':b.append("\\t");break;default:if(c<32)b.append(String.format("\\u%04x",(int)c));else b.append(c);}}return b.append('"').toString();}
    static String limit(String s,int n){return s.length()>n?s.substring(0,n):s;}
    static String env(String name,String fallback){String v=System.getenv(name);return v==null?fallback:v;}
    static void json(HttpExchange x,int code,String s)throws IOException{send(x,code,s,"application/json; charset=utf-8");}
    static void send(HttpExchange x,int code,String s,String type)throws IOException{byte[] b=s.getBytes(StandardCharsets.UTF_8);x.getResponseHeaders().set("Content-Type",type);x.sendResponseHeaders(code,b.length);try(OutputStream out=x.getResponseBody()){out.write(b);}}
}
