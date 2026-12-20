package app.pulsecore.mobile;
import android.content.*;
import android.database.*;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import java.io.*;
public final class Apk extends ContentProvider {
 static final Uri URI=Uri.parse("content://app.pulsecore.mobile.updates/PulseCore.apk");
 static File file(Context c){return new File(c.getCacheDir(),"upgrade.apk");}
 public boolean onCreate(){return true;}
 public String getType(Uri u){return "application/vnd.android.package-archive";}
 public ParcelFileDescriptor openFile(Uri u,String mode)throws FileNotFoundException{
  if(!URI.equals(u)||!"r".equals(mode))throw new FileNotFoundException();
  return ParcelFileDescriptor.open(file(getContext()),ParcelFileDescriptor.MODE_READ_ONLY);
 }
 public Cursor query(Uri u,String[] p,String s,String[] a,String o){
  if(!URI.equals(u))return null;
  MatrixCursor c=new MatrixCursor(p==null?new String[]{"_display_name","_size"}:p);
  MatrixCursor.RowBuilder row=c.newRow();
  for(String k:c.getColumnNames())row.add("_size".equals(k)?Long.valueOf(file(getContext()).length()):"_display_name".equals(k)?"PulseCore.apk":null);
  return c;
 }
 public int delete(Uri u,String s,String[] a){throw new UnsupportedOperationException();}
 public int update(Uri u,ContentValues v,String s,String[] a){throw new UnsupportedOperationException();}
 public Uri insert(Uri u,ContentValues v){throw new UnsupportedOperationException();}
}
