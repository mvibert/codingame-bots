import java.util.*;
class Player {
  public static void main(String[] a){
    Scanner in=new Scanner(System.in); int turn=0;
    while(true){
      StringBuilder sb=new StringBuilder("S ");
      int x=in.nextInt(),y=in.nextInt(); sb.append(x+" "+y);
      int h=in.nextInt(); sb.append(" H "+h);
      for(int i=0;i<h;i++) sb.append(" "+in.nextInt()+" "+in.nextInt()+" "+in.nextInt());
      int z=in.nextInt(); sb.append(" Z "+z);
      for(int i=0;i<z;i++) sb.append(" "+in.nextInt()+" "+in.nextInt()+" "+in.nextInt()+" "+in.nextInt()+" "+in.nextInt());
      if(turn<3) System.err.println(sb);
      turn++;
      System.out.println(x+" "+y);
    }
  }
}
