package app.pulsecore.mobile;
final class Version {
 static long score(String version){
  if(version==null||!version.matches("v?(0|[1-9][0-9]{0,5})\\.(0|[1-9][0-9]{0,5})\\.(0|[1-9][0-9]{0,5})"))return -1;
  long value=0;for(String part:version.replace("v","").split("\\."))value=value*1000000+Integer.parseInt(part);
  return value;
 }
}
