import org.mapsforge.core.model.*; import org.mapsforge.map.reader.*; import org.mapsforge.map.datastore.*; import org.mapsforge.core.util.*;
import java.io.*; import java.util.*;
public class ExtractMap { 
 static String esc(String s){return "\""+s.replace("\\","\\\\").replace("\"","\\\"").replace("\n"," ").replace("\r"," ")+"\"";}
 static String tags(List<Tag> t){StringBuilder b=new StringBuilder("{");for(Tag x:t){if(b.length()>1)b.append(",");b.append(esc(x.key)).append(":").append(esc(x.value));}return b.append("}").toString();}
 public static void main(String[] a)throws Exception{
  MapFile m=new MapFile(new File(a[0]),"zh"); double S=Double.parseDouble(a[1]),W=Double.parseDouble(a[2]),N=Double.parseDouble(a[3]),E=Double.parseDouble(a[4]);
  byte z=14; int ts=256; int x0=MercatorProjection.longitudeToTileX(W,z),x1=MercatorProjection.longitudeToTileX(E,z),y0=MercatorProjection.latitudeToTileY(N,z),y1=MercatorProjection.latitudeToTileY(S,z);
  System.err.println(m.getMapFileInfo().zoomLevelMin+" "+m.getMapFileInfo().languagesPreference+" tiles "+(x1-x0+1)*(y1-y0+1));
  PrintWriter w=new PrintWriter(new OutputStreamWriter(new FileOutputStream(a[5]),"UTF-8"));
  for(int x=x0;x<=x1;x++)for(int y=y0;y<=y1;y++){ MapReadResult r=m.readMapData(new Tile(x,y,z,ts)); if(r==null)continue;
   for(PointOfInterest p:r.pois) w.println("{\"k\":\"n\",\"tx\":"+x+",\"ty\":"+y+",\"p\":["+p.position.latitude+","+p.position.longitude+"],\"t\":"+tags(p.tags)+"}");
   for(Way q:r.ways){ StringBuilder b=new StringBuilder("["); for(LatLong[] l:q.latLongs){ if(b.length()>1)b.append(","); b.append("["); for(int i=0;i<l.length;i++){ if(i>0)b.append(","); b.append("[").append(l[i].latitude).append(",").append(l[i].longitude).append("]");} b.append("]");} b.append("]");
    w.println("{\"k\":\"w\",\"tx\":"+x+",\"ty\":"+y+",\"g\":"+b+",\"t\":"+tags(q.tags)+"}"); } }
  w.close(); } }
