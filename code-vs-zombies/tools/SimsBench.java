import java.io.*; import java.nio.file.*; import java.util.*;
public class SimsBench {
  public static void main(String[] a) throws Exception {
    List<String> st = Files.readAllLines(Paths.get("states.txt"));
    for (String t : a[1].split(",")) {
      String line = st.get(Integer.parseInt(t)-1); Game g = Referee.parse(line.substring(line.indexOf(' ')+1));
      Process p = new ProcessBuilder("java","-cp",a[0],"Player").start();
      BufferedWriter w = new BufferedWriter(new OutputStreamWriter(p.getOutputStream()));
      BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream()));
      BufferedReader e = new BufferedReader(new InputStreamReader(p.getErrorStream()));
      StringBuilder sb = new StringBuilder("T"+t);
      for (int k=0;k<4 && !g.over;k++){ w.write(Referee.input(g)); w.flush(); String o=r.readLine(); String[] q=o.trim().split(" "); g.step(Integer.parseInt(q[0]),Integer.parseInt(q[1]));
        String l; while((l=e.readLine())!=null && !l.startsWith("sims=")); sb.append(" | ").append(l); }
      p.destroy(); System.out.println(sb);
    }
  }
}
