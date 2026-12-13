# Read after openconnect/android/Makefile (see ../Makefile). GnuTLS 3.8.14 and
# later no longer bundle libtasn1, so build it first.

LIBTASN1_VER := 4.21.0
LIBTASN1_TAR := libtasn1-$(LIBTASN1_VER).tar.gz
LIBTASN1_SHA := 1d8a444a223cc5464240777346e125de51d8e6abf0b8bac742ac84609167dc87
LIBTASN1_SRC := sources/libtasn1-$(LIBTASN1_VER)
LIBTASN1_BUILD := $(TRIPLET)/libtasn1

# mirror used by fetch.sh
export libtasn1_MIRROR_0 := https://ftp.gnu.org/gnu/libtasn1

$(LIBTASN1_TAR):
	$(FETCH) $@ $(LIBTASN1_SHA)

$(LIBTASN1_SRC)/configure: $(LIBTASN1_TAR)
	mkdir -p sources
	tar xzf $< -C sources
	touch $@

$(LIBTASN1_BUILD)/Makefile: $(OC_SYSROOT) $(LIBTASN1_SRC)/configure
	mkdir -p $(LIBTASN1_BUILD)
	cd $(LIBTASN1_BUILD) && ../../$(LIBTASN1_SRC)/configure $(CONFIGURE_ARGS) \
		--disable-doc

$(OC_SYSROOT)/lib/libtasn1.la: $(LIBTASN1_BUILD)/Makefile
	$(MAKE) -C $(LIBTASN1_BUILD)/lib
	$(MAKEINSTALL) -C $(LIBTASN1_BUILD)/lib install

$(GNUTLS_BUILD)/Makefile: $(OC_SYSROOT)/lib/libtasn1.la
