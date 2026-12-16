package org.junit;
public class Assume { public static void assumeTrue(String message, boolean b) { if (!b) throw new RuntimeException("SKIP: " + message); } }
