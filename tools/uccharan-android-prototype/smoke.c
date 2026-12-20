#include <stdio.h>
#include <stdlib.h>
#include "uccharan.h"

static int check_text(const UccharanPhonemizer *p,
                      const char *input,
                      const char *language,
                      const char *label) {
    char *output = uccharan_phonemize(
        p, input, language, "piper", UCCHARAN_IMPROVED
    );
    if (output == NULL || output[0] == '\0') {
        fprintf(stderr, "%s phonemization failed: %s\n",
                label, uccharan_last_error());
        uccharan_string_free(output);
        return 1;
    }
    printf("%s: %s\n", label, output);
    uccharan_string_free(output);
    return 0;
}

int main(void) {
    UccharanPhonemizer *p = uccharan_new();
    if (p == NULL) {
        fputs("uccharan_new returned NULL\n", stderr);
        return 1;
    }
    int failed = 0;
    failed |= check_text(p, "नमस्ते दुनिया", "hi", "Hindi");
    failed |= check_text(p, "Hello world", "en-us", "English");
    uccharan_free(p);
    return failed ? EXIT_FAILURE : EXIT_SUCCESS;
}
