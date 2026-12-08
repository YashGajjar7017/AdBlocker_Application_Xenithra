package com.prismshield.adblocker;

interface IPrismPrivilegedService {
    String execShell(String command);
    int getUid();
    void destroy();
}
