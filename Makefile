# Compile the Gitlet application with make and remove build outputs with make clean.
PACKAGE = gitlet
RMAKE = "$(MAKE)"

.PHONY: default clean

default:
	$(RMAKE) -C $(PACKAGE) default

clean:
	$(RM) *~
	$(RMAKE) -C $(PACKAGE) clean
