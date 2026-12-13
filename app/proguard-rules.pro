# Loaded by name from META-INF/xposed/java_init.list.
-keep,allowoptimization class io.github.wxxsfxyzm.tetherncm.ModuleEntry {
    public <init>();
    public void onPackageReady(...);
}
-repackageclasses
