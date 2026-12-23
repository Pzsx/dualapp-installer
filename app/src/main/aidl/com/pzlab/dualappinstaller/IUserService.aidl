package com.pzlab.dualappinstaller;

interface IUserService {

    void destroy() = 16777114; // Reserved destroy transaction code defined by the Shizuku server

    void exit() = 1;

    String runCommand(String command) = 2;
}
