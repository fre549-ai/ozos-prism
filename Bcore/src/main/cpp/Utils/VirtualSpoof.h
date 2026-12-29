#pragma once
#include <jni.h>

void setSpoof(JNIEnv *env, jclass clazz, jobjectArray keys, jobjectArray values, jstring renderer);
