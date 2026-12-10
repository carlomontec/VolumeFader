# Keep FadeCurve enum names/values for SharedPreferences and Intent extra deserialization
-keepclassmembers enum com.carlomontec.volumefader.audio.FadeCurve {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
