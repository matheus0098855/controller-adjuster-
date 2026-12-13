package com.ca.pad;
interface IWasd {
    void destroy() = 16777114;
    String start(float dz, float sens, in int[] keys) = 1;
    void stop() = 2;
    String status() = 3;
}
