package xyz.ax1e.multiplication.app;

import javafx.application.Application;

/** Non-Application launcher entry point for JDK 21+ module/classpath compatibility. */
public final class Launcher {
  private Launcher() {}

  public static void main(String[] args) {
    Application.launch(KidsMultiplicationApp.class, args);
  }
}
