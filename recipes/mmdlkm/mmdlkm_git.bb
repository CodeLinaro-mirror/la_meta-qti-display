DESCRIPTION = "QTI mm drivers"
LICENSE = "GPL-2.0-only"
LIC_FILES_CHKSUM = "file://${COREBASE}/meta/files/common-licenses/\
${LICENSE};md5=801f80980d171dd6425610833a22dbe6"

inherit linux-kernel-base deploy

PACKAGE_ARCH = "${MACHINE_ARCH}"

PR = "r0"

DEPENDS += "virtual/kernel"

SRCREV = "${AUTOREV}"

# Kalama kernel artifacts are exported beside kernel_platform.
KERNEL_PREBUILT_PATH:kalama = "${WORKSPACE}/kernel-${MSM_KERNEL_VERSION}/out/${KERNEL_DEFCONFIG}"

do_compile[depends] += "virtual/kernel:do_shared_workdir"
do_compile[cleandirs] += "${WORKDIR}/out/${KERNEL_DEFCONFIG}"

FILESEXTRAPATHS:prepend := "${WORKSPACE}:"
SRC_URI     =  "file://display/vendor/qcom/opensource/mm-drivers/"
KERNEL_VERSION = "${@get_kernelversion_file("${STAGING_KERNEL_BUILDDIR}")}"

S = "${UNPACKDIR}/display/vendor/qcom/opensource/mm-drivers"


# Keep the DDK source outside BitBake's mutable ${WORKDIR}/sources tree.
# build_module.sh creates an output symlink for MODULE_OUT and can remove the
# EXT_MODULES path while preparing that symlink.  The display source tree is
# stable at ${WORKSPACE}/display and is exposed through the kernel-platform
# workspace by do_compile().
EXT_MODULES = "../../display/vendor/qcom/opensource/mm-drivers"
EXTRA_OEMAKE += "TARGET_SUPPORT=${BASEMACHINE}"
# Keep the module destination separate from the path that build_module.sh
# derives from EXT_MODULES; otherwise its output symlink aliases this path.
MODULE_OUT = "${WORKDIR}/module-out/mm-drivers"
DDK_VARIANT = "${KERNEL_DEFCONFIG_VARIANT}"

# Disable parallel make
PARALLEL_MAKE = ""

# Disable parallel make
PARALLEL_MAKE = "-j1"

do_configure[noexec] = "1"

do_compile:prepend() {
    # The MM driver DDK BUILD files import target_variants.bzl through the
    # kernel-platform Bazel workspace. Expose only this recipe's source tree
    # at that package label; do not modify the upstream common or soc-repo
    # trees.
    ddk_mm_drivers_root="${KERNEL_PLATFORM_PATH}/vendor/qcom/opensource/mm-drivers"
    ddk_mm_drivers_source="${WORKSPACE}/display/vendor/qcom/opensource/mm-drivers"

    if [ -L "${ddk_mm_drivers_root}" ]; then
        if [ "$(readlink "${ddk_mm_drivers_root}")" != "${ddk_mm_drivers_source}" ]; then
            rm -f "${ddk_mm_drivers_root}"
        fi
    elif [ -e "${ddk_mm_drivers_root}" ]; then
        bbfatal "DDK MM drivers source path already exists: ${ddk_mm_drivers_root}"
    fi

    if [ ! -f "${ddk_mm_drivers_source}/BUILD.bazel" ]; then
        bbfatal "Missing MM drivers Bazel package: ${ddk_mm_drivers_source}/BUILD.bazel"
    fi

    install -d "$(dirname "${ddk_mm_drivers_root}")"
    if [ ! -L "${ddk_mm_drivers_root}" ]; then
        ln -s "${ddk_mm_drivers_source}" "${ddk_mm_drivers_root}"
    fi
    trap 'if [ -L "${ddk_mm_drivers_root}" ] && [ "$(readlink "${ddk_mm_drivers_root}")" = "${ddk_mm_drivers_source}" ]; then rm -f "${ddk_mm_drivers_root}"; fi' EXIT
}

do_compile:append() {
    # BitBake may restore its task-level EXIT trap after the prepend hook;
    # explicitly remove the exact temporary link on successful completion.
    if [ -L "${KERNEL_PLATFORM_PATH}/vendor/qcom/opensource/mm-drivers" ] && \
       [ "$(readlink "${KERNEL_PLATFORM_PATH}/vendor/qcom/opensource/mm-drivers")" = "${WORKSPACE}/display/vendor/qcom/opensource/mm-drivers" ]; then
        rm -f "${KERNEL_PLATFORM_PATH}/vendor/qcom/opensource/mm-drivers"
    fi
}

do_compile() {
    cd ${KERNEL_PLATFORM_PATH}
    for ddk_target in msm_hw_fence sync_fence msm_ext_display; do
        TARGET_BOARD_PLATFORM=${TARGET_BOARD_PLATFORM} \
        VARIANT=${DDK_VARIANT} \
        SUBTARGET_REGEX=${ddk_target} \
        BUILD_CONFIG=${KERNEL_BUILD_CONFIG} \
        KERNEL_KIT=${KERNEL_PREBUILT_PATH} \
        OUT_DIR=${WORKDIR}/out/${KERNEL_DEFCONFIG} \
        EXT_MODULES=${EXT_MODULES} \
        ROOTDIR=${WORKDIR}/ \
        INPLACE_COMPILE=y \
        MODULE_OUT=${MODULE_OUT} \
        KERNEL_UAPI_HEADERS_DIR=${STAGING_KERNEL_BUILDDIR} \
        ENABLE_DDK_BUILD=true \
        ./build/build_module.sh
    done
}

do_install() {
    install -d ${D}/${nonarch_base_libdir}/modules/${KERNEL_VERSION}
    install -m 0755 ${MODULE_OUT}/msm_hw_fence.ko -D ${D}/${nonarch_base_libdir}/modules/${KERNEL_VERSION}
    install -m 0755 ${MODULE_OUT}/sync_fence.ko -D ${D}/${nonarch_base_libdir}/modules/${KERNEL_VERSION}
    install -m 0755 ${MODULE_OUT}/msm_ext_display.ko -D ${D}/${nonarch_base_libdir}/modules/${KERNEL_VERSION}
    install -m 0755 ${MODULE_OUT}/Module.symvers -D ${D}${base_libdir}/modules/${KERNEL_VERSION}/mm-drivers/Module.symvers
}

do_deploy() {
# Deploy unstripped kernel modules into ${DEPLOYDIR}/kernel_modules for debugging purposes
    install -d ${DEPLOYDIR}/kernel_modules
    for kmod in $(find ${D} -name "*.ko") ; do
        install -m 0644 $kmod ${DEPLOYDIR}/kernel_modules
    done
}

#addtask do_deploy after do_install

FILES:${PN} += "${sysconfdir}/*"
FILES:${PN} += "${nonarch_base_libdir}/modules/${KERNEL_VERSION}/*"
