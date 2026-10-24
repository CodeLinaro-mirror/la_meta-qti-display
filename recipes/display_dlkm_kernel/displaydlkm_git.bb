DESCRIPTION = "QTI Display drivers"
LICENSE = "GPL-2.0-only"
LIC_FILES_CHKSUM = "file://${COREBASE}/meta/files/common-licenses/\
${LICENSE};md5=801f80980d171dd6425610833a22dbe6"

inherit linux-kernel-base deploy

PACKAGE_ARCH = "${MACHINE_ARCH}"

PR = "r0"

DEPENDS += "virtual/kernel displaydlkm-headers"
DEPENDS:append += "mmdlkm mmrm-kernel"

# Kalama kernel artifacts are exported beside kernel_platform.
KERNEL_PREBUILT_PATH:kalama = "${WORKSPACE}/kernel-${MSM_KERNEL_VERSION}/out/${KERNEL_DEFCONFIG}"

do_configure[depends] += "virtual/kernel:do_shared_workdir"

FILESEXTRAPATHS:prepend := "${WORKSPACE}:"
SRC_URI    =  "file://display/vendor/qcom/opensource/display-drivers/"
SRC_URI    +=  "file://start_display_le"
SRC_URI    +=  "file://display@.service"
SRC_URI    +=  "file://display_load.conf"
KERNEL_VERSION = "${@get_kernelversion_file("${STAGING_KERNEL_BUILDDIR}")}"

S = "${UNPACKDIR}/display/vendor/qcom/opensource/display-drivers"

EXT_MODULES = "${@os.path.relpath("${S}","${KERNEL_PLATFORM_PATH}")}"
EXTRA_OEMAKE += "TARGET_SUPPORT=${BASEMACHINE}"
MODULE_OUT = "${WORKDIR}/display/vendor/qcom/opensource/display-drivers/msm"
DDK_VARIANT = "${KERNEL_DEFCONFIG_VARIANT}"

# Disable parallel make
PARALLEL_MAKE = ""

# Disable parallel make
PARALLEL_MAKE = "-j1"

do_configure() {
	cp -f ${B}/Makefile.am ${B}/Makefile
}

do_compile:prepend() {
    # The display DDK BUILD files reference the MMRM package from the
    # kernel-platform Bazel workspace.  Keep the upstream kernel trees
    # untouched and expose the workspace copy only for this recipe task.
    ddk_mmrm_root="${KERNEL_PLATFORM_PATH}/vendor/qcom/opensource/mmrm-driver"
    ddk_mmrm_source="${WORKSPACE}/vendor/qcom/opensource/mmrm-driver"
    ddk_mm_drivers_root="${KERNEL_PLATFORM_PATH}/vendor/qcom/opensource/mm-drivers"
    ddk_mm_drivers_source="${WORKSPACE}/display/vendor/qcom/opensource/mm-drivers"
    ddk_mmrm_link_marker="${WORKDIR}/.displaydlkm-mmrm-link-created"
    ddk_mm_drivers_link_marker="${WORKDIR}/.displaydlkm-mm-drivers-link-created"
    ddk_mmrm_link_created=0
    ddk_mm_drivers_link_created=0

    if [ -L "${ddk_mmrm_root}" ]; then
        if [ "$(readlink "${ddk_mmrm_root}")" != "${ddk_mmrm_source}" ]; then
            rm -f "${ddk_mmrm_root}"
        fi
    elif [ -e "${ddk_mmrm_root}" ]; then
        if [ ! -f "${ddk_mmrm_root}/BUILD.bazel" ]; then
            bbfatal "Existing DDK MMRM path is not a Bazel package: ${ddk_mmrm_root}"
        fi
    fi

    if [ ! -e "${ddk_mmrm_root}" ] && [ ! -f "${ddk_mmrm_source}/BUILD.bazel" ]; then
        bbfatal "Missing MMRM Bazel package: ${ddk_mmrm_source}/BUILD.bazel"
    fi

    if [ -L "${ddk_mm_drivers_root}" ]; then
        if [ "$(readlink "${ddk_mm_drivers_root}")" != "${ddk_mm_drivers_source}" ]; then
            rm -f "${ddk_mm_drivers_root}"
        fi
    elif [ -e "${ddk_mm_drivers_root}" ]; then
        if [ ! -f "${ddk_mm_drivers_root}/BUILD.bazel" ]; then
            bbfatal "Existing DDK MM drivers path is not a Bazel package: ${ddk_mm_drivers_root}"
        fi
    fi

    if [ ! -e "${ddk_mm_drivers_root}" ] && [ ! -f "${ddk_mm_drivers_source}/BUILD.bazel" ]; then
        bbfatal "Missing MM drivers Bazel package: ${ddk_mm_drivers_source}/BUILD.bazel"
    fi

    install -d "$(dirname "${ddk_mmrm_root}")"
    if [ ! -e "${ddk_mmrm_root}" ]; then
        ln -s "${ddk_mmrm_source}" "${ddk_mmrm_root}"
        : > "${ddk_mmrm_link_marker}"
        ddk_mmrm_link_created=1
    fi
    if [ ! -e "${ddk_mm_drivers_root}" ]; then
        ln -s "${ddk_mm_drivers_source}" "${ddk_mm_drivers_root}"
        : > "${ddk_mm_drivers_link_marker}"
        ddk_mm_drivers_link_created=1
    fi
    trap 'if [ "${ddk_mmrm_link_created}" -eq 1 ]; then rm -f "${ddk_mmrm_root}"; fi; if [ "${ddk_mm_drivers_link_created}" -eq 1 ]; then rm -f "${ddk_mm_drivers_root}"; fi' EXIT
}

do_compile:append() {
    if [ -f "${WORKDIR}/.displaydlkm-mmrm-link-created" ] && [ -L "${KERNEL_PLATFORM_PATH}/vendor/qcom/opensource/mmrm-driver" ]; then
        rm -f "${KERNEL_PLATFORM_PATH}/vendor/qcom/opensource/mmrm-driver"
    fi
    if [ -f "${WORKDIR}/.displaydlkm-mm-drivers-link-created" ] && [ -L "${KERNEL_PLATFORM_PATH}/vendor/qcom/opensource/mm-drivers" ]; then
        rm -f "${KERNEL_PLATFORM_PATH}/vendor/qcom/opensource/mm-drivers"
    fi
    rm -f "${WORKDIR}/.displaydlkm-mmrm-link-created" \
          "${WORKDIR}/.displaydlkm-mm-drivers-link-created"
}

do_compile() {
    cd ${KERNEL_PLATFORM_PATH}
    TARGET_BOARD_PLATFORM=${TARGET_BOARD_PLATFORM} \
    VARIANT=${DDK_VARIANT} \
    BUILD_CONFIG=${KERNEL_BUILD_CONFIG} \
    KERNEL_KIT=${KERNEL_PREBUILT_PATH} \
    OUT_DIR=${WORKDIR}/out/${KERNEL_DEFCONFIG} \
    EXT_MODULES=${EXT_MODULES} \
    ROOTDIR=${WORKDIR}/ \
    INPLACE_COMPILE=y \
    MODULE_OUT=${MODULE_OUT} \
    KERNEL_UAPI_HEADERS_DIR=${STAGING_KERNEL_BUILDDIR} \
    ENABLE_DDK_BUILD=true \
    ./build/build_module.sh \
    KBUILD_EXTRA_SYMBOLS=${STAGING_DIR_HOST}/lib/modules/${KERNEL_VERSION}/mm-drivers/Module.symvers \
    KBUILD_EXTRA_SYMBOLS+=${STAGING_DIR_HOST}/lib/modules/${KERNEL_VERSION}/Module.symvers
}

do_install() {
	install -d ${D}${sysconfdir}/initscripts
	install -m 755 ${UNPACKDIR}/start_display_le ${D}${sysconfdir}/initscripts
	install -d ${D}${nonarch_base_libdir}/modules/${KERNEL_VERSION}
	install -m 0755 ${MODULE_OUT}/msm_drm.ko -D ${D}${nonarch_base_libdir}/modules/${KERNEL_VERSION}
	install -m 0755 ${MODULE_OUT}/lt9611uxc.ko -D ${D}${nonarch_base_libdir}/modules/${KERNEL_VERSION}
	install -m 0644 ${UNPACKDIR}/display@.service -D ${D}${systemd_unitdir}/system/display@.service
	install -m 0755 ${UNPACKDIR}/display_load.conf -D ${D}${sysconfdir}/modules-load.d/display_load.conf
}

do_install:append:kalama() {
    # DSI's asynchronous firmware callback cannot retry a deferred bridge bind.
    # Load the RB5 HDMI bridge before msm_drm starts that callback.
    install -d ${D}${sysconfdir}/modprobe.d
    printf '%s\n' 'softdep msm_drm pre: lt9611uxc' \
        > ${D}${sysconfdir}/modprobe.d/msm-drm.conf
}

do_deploy() {
	install -d ${DEPLOYDIR}/kernel_modules
	cp -rp ${MODULE_OUT}/msm_drm.ko ${DEPLOYDIR}/kernel_modules
	cp -rp ${MODULE_OUT}/lt9611uxc.ko ${DEPLOYDIR}/kernel_modules
}

addtask do_deploy after do_install

FILES:${PN} += "${sysconfdir}/*"
FILES:${PN} += "/etc/initscripts/start_display_le"
FILES:${PN} += "${systemd_unitdir}/system/display@.service"
FILES:${PN} += "${nonarch_base_libdir}/modules/${KERNEL_VERSION}/*"
