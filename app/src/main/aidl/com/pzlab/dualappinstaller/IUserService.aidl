package com.pzlab.dualappinstaller;

interface IUserService {

    void destroy() = 16777114; // Reserved destroy transaction code defined by the Shizuku server

    void exit() = 1;

    String runCommand(String command) = 2;

    // One-off console command with a caller-chosen timeout in seconds (v1.0.7: 15s).
    String runCommandTimeout(String command, int timeoutSeconds) = 3;
}
