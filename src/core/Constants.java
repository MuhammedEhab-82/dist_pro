package core;
/*
  Shared constant values used across the application.

  <p>Planned values: default TCP port, default Web API port, heartbeat interval, worker
  timeout, and message size limits. Constants only; no logic belongs here.</p>

  <p>TODO: add the agreed values in a later phase.</p>
 */

public final class Constants {



    public static final int DEFAULT_TCP_PORT = 5000;
    public static final int DEFAULT_WEB_PORT = 8080;

    public static final long HEARTBEAT_INTERVAL_MS = 3000;
    public static final long HEARTBEAT_TIMEOUT_MS = 10000;
}