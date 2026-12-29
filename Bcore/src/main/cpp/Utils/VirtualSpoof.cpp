// Ozos Prism: identidade de aparelho e GPU vistas pelo processo convidado.
#define VK_NO_PROTOTYPES
#include "VirtualSpoof.h"
#include <GLES2/gl2.h>
#include <android/log.h>
#include <cstring>
#include <dlfcn.h>
#include <map>
#include <string>
#include <sys/system_properties.h>
#include <vulkan/vulkan.h>
#include "Dobby/dobby.h"

#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, "OzosSpoof", __VA_ARGS__)

namespace {
std::map<std::string, std::string> g_props;
std::string g_renderer;

int (*orig_get)(const char *, char *);
void (*orig_read)(const prop_info *, void (*)(void *, const char *, const char *, uint32_t), void *);
const GLubyte *(*orig_gl2)(GLenum);
const GLubyte *(*orig_gl3)(GLenum);
PFN_vkGetPhysicalDeviceProperties orig_vkProps, ptr_vkProps;
PFN_vkGetPhysicalDeviceProperties2 orig_vkProps2, ptr_vkProps2;
PFN_vkGetInstanceProcAddr orig_gipa;

int my_get(const char *name, char *value) {
    auto it = g_props.find(name);
    if (it == g_props.end()) return orig_get(name, value);
    strlcpy(value, it->second.c_str(), PROP_VALUE_MAX);
    return static_cast<int>(strlen(value));
}

struct ReadContext {
    void (*callback)(void *, const char *, const char *, uint32_t);
    void *cookie;
};

void on_read(void *data, const char *name, const char *value, uint32_t serial) {
    auto *context = static_cast<ReadContext *>(data);
    auto it = g_props.find(name);
    context->callback(context->cookie, name,
                      it == g_props.end() ? value : it->second.c_str(), serial);
}

void my_read(const prop_info *info, void (*callback)(void *, const char *, const char *, uint32_t),
             void *cookie) {
    ReadContext context{callback, cookie};
    orig_read(info, on_read, &context);
}

const GLubyte *fake_string(GLenum name) {
    if (name == GL_RENDERER) return reinterpret_cast<const GLubyte *>(g_renderer.c_str());
    if (name == GL_VENDOR) return reinterpret_cast<const GLubyte *>("Qualcomm");
    return nullptr;
}

const GLubyte *my_gl2(GLenum name) {
    const GLubyte *fake = fake_string(name);
    return fake ? fake : orig_gl2(name);
}

const GLubyte *my_gl3(GLenum name) {
    const GLubyte *fake = fake_string(name);
    return fake ? fake : orig_gl3(name);
}

void rewrite(VkPhysicalDeviceProperties *props) {
    strlcpy(props->deviceName, g_renderer.c_str(), VK_MAX_PHYSICAL_DEVICE_NAME_SIZE);
    props->vendorID = 0x5143;  // Qualcomm
}

VKAPI_ATTR void VKAPI_CALL my_vkProps(VkPhysicalDevice device, VkPhysicalDeviceProperties *props) {
    orig_vkProps(device, props);
    rewrite(props);
}

VKAPI_ATTR void VKAPI_CALL my_vkProps2(VkPhysicalDevice device, VkPhysicalDeviceProperties2 *props) {
    orig_vkProps2(device, props);
    rewrite(&props->properties);
}

VKAPI_ATTR void VKAPI_CALL via_gipa_props(VkPhysicalDevice device, VkPhysicalDeviceProperties *props) {
    ptr_vkProps(device, props);
    rewrite(props);
}

VKAPI_ATTR void VKAPI_CALL via_gipa_props2(VkPhysicalDevice device, VkPhysicalDeviceProperties2 *props) {
    ptr_vkProps2(device, props);
    rewrite(&props->properties);
}

VKAPI_ATTR PFN_vkVoidFunction VKAPI_CALL my_gipa(VkInstance instance, const char *name) {
    PFN_vkVoidFunction real = orig_gipa(instance, name);
    if (!real || !name) return real;
    if (!strcmp(name, "vkGetPhysicalDeviceProperties")) {
        ptr_vkProps = reinterpret_cast<PFN_vkGetPhysicalDeviceProperties>(real);
        return reinterpret_cast<PFN_vkVoidFunction>(via_gipa_props);
    }
    if (!strcmp(name, "vkGetPhysicalDeviceProperties2") ||
        !strcmp(name, "vkGetPhysicalDeviceProperties2KHR")) {
        ptr_vkProps2 = reinterpret_cast<PFN_vkGetPhysicalDeviceProperties2>(real);
        return reinterpret_cast<PFN_vkVoidFunction>(via_gipa_props2);
    }
    return real;
}

template <typename Function>
void hook(void *library, const char *symbol, Function replacement, Function *original) {
    void *target = library ? dlsym(library, symbol) : nullptr;
    bool ok = target && DobbyHook(target, reinterpret_cast<void *>(replacement),
                                  reinterpret_cast<void **>(original)) == 0;
    LOGI("hook %s: %s", symbol, ok ? "ok" : "falhou");
}

std::string to_string(JNIEnv *env, jstring value) {
    if (!value) return "";
    const char *chars = env->GetStringUTFChars(value, nullptr);
    std::string result = chars ? chars : "";
    if (chars) env->ReleaseStringUTFChars(value, chars);
    return result;
}
}  // namespace

void setSpoof(JNIEnv *env, jclass, jobjectArray keys, jobjectArray values, jstring renderer) {
    static bool installed = false;
    if (installed) return;
    installed = true;

    jsize count = env->GetArrayLength(keys);
    for (jsize i = 0; i < count; ++i) {
        auto key = static_cast<jstring>(env->GetObjectArrayElement(keys, i));
        auto value = static_cast<jstring>(env->GetObjectArrayElement(values, i));
        g_props[to_string(env, key)] = to_string(env, value);
    }
    g_renderer = to_string(env, renderer);

    void *libc = dlopen("libc.so", RTLD_NOW);
    hook(libc, "__system_property_get", my_get, &orig_get);
    hook(libc, "__system_property_read_callback", my_read, &orig_read);
    if (g_renderer.empty()) return;

    void *gl2 = dlopen("libGLESv2.so", RTLD_NOW);
    void *gl3 = dlopen("libGLESv3.so", RTLD_NOW);
    hook(gl2, "glGetString", my_gl2, &orig_gl2);
    if (gl3 && dlsym(gl3, "glGetString") != (gl2 ? dlsym(gl2, "glGetString") : nullptr)) {
        hook(gl3, "glGetString", my_gl3, &orig_gl3);
    }
    void *vulkan = dlopen("libvulkan.so", RTLD_NOW);
    hook(vulkan, "vkGetPhysicalDeviceProperties", my_vkProps, &orig_vkProps);
    hook(vulkan, "vkGetPhysicalDeviceProperties2", my_vkProps2, &orig_vkProps2);
    hook(vulkan, "vkGetInstanceProcAddr", my_gipa, &orig_gipa);
}
