package android.os;
public class Bundle {
    public void putByteArray(String k, byte[] v) {}
    public byte[] getByteArray(String k) { return null; }
    public void putInt(String k, int v) {}
    public int getInt(String k) { return 0; }
    public void putString(String k, String v) {}
    public String getString(String k, String d) { return d; }
    public boolean containsKey(String k) { return false; }
}