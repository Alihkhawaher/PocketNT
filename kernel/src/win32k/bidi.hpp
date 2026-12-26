// Arabic and Hebrew in what the kernel writes itself, the titles of windows and their menus: the letters in the order
// and the forms in which they are seen. Programs' own text needs none of this, as gdi32 shapes it (Uniscribe).
//
// A short form of Unicode's bidirectional algorithm, for one line without control characters: letters, numbers, and what
// is between them. Letters are joined with the presentation forms U+FB50.. and U+FE70.., which Windows' fonts have.
#pragma once
#include <algorithm>
#include <string>
#include <vector>

namespace pn::win32k {

namespace bidi {

inline bool mark(char16_t c) { return (c >= 0x610 && c <= 0x61A) || (c >= 0x64B && c <= 0x65F) || c == 0x670; }
inline bool right_to_left(char16_t c) {
    return (c >= 0x590 && c < 0x8FF && !(c >= 0x660 && c <= 0x66C)) || (c >= 0xFB1D && c <= 0xFDFF) || (c >= 0xFE70 && c <= 0xFEFC);
}
inline bool digit(char16_t c) { return (c >= u'0' && c <= u'9') || (c >= 0x660 && c <= 0x669); }
inline bool left_to_right(char16_t c) {
    return (c >= u'A' && c <= u'Z') || (c >= u'a' && c <= u'z') || (c >= 0xC0 && c < 0x590 && c != 0xD7 && c != 0xF7) ||
           (c >= 0x900 && c < 0x2000) || (c >= 0x2C00 && c < 0xFB00 && !(c >= 0x3000 && c < 0x3005));
}

// The first form of a letter (alone; then at a word's end, start and middle), 0 for one that does not join.
// `both`: it joins the next letter too.
inline char16_t forms(char16_t c, bool& both) {
    static constexpr struct { char16_t form; bool both; } kLetters[] = {  // from U+0622
        {0xFE81, false}, {0xFE83, false}, {0xFE85, false}, {0xFE87, false}, {0xFE89, true}, {0xFE8D, false}, {0xFE8F, true},
        {0xFE93, false}, {0xFE95, true}, {0xFE99, true}, {0xFE9D, true}, {0xFEA1, true}, {0xFEA5, true}, {0xFEA9, false},
        {0xFEAB, false}, {0xFEAD, false}, {0xFEAF, false}, {0xFEB1, true}, {0xFEB5, true}, {0xFEB9, true}, {0xFEBD, true},
        {0xFEC1, true}, {0xFEC5, true}, {0xFEC9, true}, {0xFECD, true}};
    static constexpr struct { char16_t form; bool both; } kMore[] = {  // from U+0641
        {0xFED1, true}, {0xFED5, true}, {0xFED9, true}, {0xFEDD, true}, {0xFEE1, true}, {0xFEE5, true}, {0xFEE9, true},
        {0xFEED, false}, {0xFEEF, false}, {0xFEF1, true}};
    char16_t form = 0;
    both = false;
    if (c >= 0x622 && c <= 0x63A) form = kLetters[c - 0x622].form, both = kLetters[c - 0x622].both;
    else if (c >= 0x641 && c <= 0x64A) form = kMore[c - 0x641].form, both = kMore[c - 0x641].both;
    else switch (c) {  // of Persian and Urdu
        case 0x67E: form = 0xFB56; both = true; break;
        case 0x686: form = 0xFB7A; both = true; break;
        case 0x698: form = 0xFB8A; break;
        case 0x6A9: form = 0xFB8E; both = true; break;
        case 0x6AF: form = 0xFB92; both = true; break;
        case 0x6CC: form = 0xFBFC; both = true; break;
    }
    return form;
}

inline char16_t mirrored(char16_t c) {
    static constexpr char16_t kPairs[] = u"()[]{}<>\u00AB\u00BB";
    for (size_t i = 0; i + 1 < std::size(kPairs); ++i)
        if (c == kPairs[i]) return kPairs[i ^ 1];
    return c;
}

}  // namespace bidi

// `at`, if given, is the place of a letter in `s`, and becomes its place in what is returned; -1 stays.
inline std::u16string as_seen(const std::u16string& s, int* at = nullptr) {
    using namespace bidi;
    if (std::none_of(s.begin(), s.end(), right_to_left)) return s;

    // The letters in their forms. Vowel signs go: where they belong depends on the letter.
    struct Seen { char16_t c; int from; };
    std::vector<Seen> v;
    for (size_t i = 0; i < s.size(); ++i)
        if (!mark(s[i])) v.push_back({s[i], static_cast<int>(i)});
    std::vector<Seen> joined;
    bool open = false;  // the letter before joins this one
    for (size_t i = 0; i < v.size(); ++i) {
        const char16_t c = v[i].c;
        bool both;
        char16_t form = forms(c, both);
        if (!form) {
            open = c == 0x640;  // the line that lengthens a word
            joined.push_back(v[i]);
            continue;
        }
        const char16_t next = i + 1 < v.size() ? v[i + 1].c : 0;
        if (c == 0x644 && (next == 0x622 || next == 0x623 || next == 0x625 || next == 0x627)) {  // lam and alef are one
            form = next == 0x622 ? 0xFEF5 : next == 0x623 ? 0xFEF7 : next == 0x625 ? 0xFEF9 : 0xFEFB;
            joined.push_back({static_cast<char16_t>(form + open), v[i].from});
            open = false;
            ++i;
            continue;
        }
        bool any;
        const bool on = both && (next == 0x640 || forms(next, any));
        joined.push_back({static_cast<char16_t>(form + (on ? 2 : 0) + open), v[i].from});
        open = on;
    }

    // Levels: even from left to right, odd from right to left. The first letter decides for the line.
    const size_t n = joined.size();
    int base = 0;
    for (const Seen& x : joined)
        if (right_to_left(x.c) || left_to_right(x.c)) {
            base = right_to_left(x.c);
            break;
        }
    std::vector<int> level(n, -1);
    bool in_right = base;  // the last letter was of a language from right to left
    for (size_t i = 0; i < n; ++i) {
        const char16_t c = joined[i].c;
        if (right_to_left(c)) level[i] = 1, in_right = true;
        else if (left_to_right(c)) level[i] = base ? 2 : 0, in_right = false;
        else if (digit(c)) level[i] = in_right || base ? 2 : 0;
        else if (i && i + 1 < n && digit(joined[i - 1].c) && digit(joined[i + 1].c) && (c == u'.' || c == u',' || c == u':' || c == u'/'))
            level[i] = level[i - 1];
    }
    for (size_t i = 0; i < n;) {  // what is between goes with its neighbours if they agree, else with the line
        if (level[i] >= 0) {
            ++i;
            continue;
        }
        size_t end = i;
        while (end < n && level[end] < 0) ++end;
        auto side = [&](size_t k) { return digit(joined[k].c) && level[k] == 2 && !(base && k && level[k - 1] == 2 && left_to_right(joined[k - 1].c)) ? 1 : level[k] & 1; };
        const int before = i ? side(i - 1) : base, after = end < n ? side(end) : base;
        const int of = before == after ? before : base;
        for (; i < end; ++i) level[i] = of ? 1 : base ? 2 : 0;
    }
    for (size_t i = 0; i < n; ++i)
        if (level[i] & 1) joined[i].c = mirrored(joined[i].c);
    for (int l = 2; l > 0; --l)
        for (size_t i = 0; i < n;) {
            size_t end = i;
            while (end < n && level[end] >= l) ++end;
            std::reverse(joined.begin() + static_cast<long>(i), joined.begin() + static_cast<long>(end));
            std::reverse(level.begin() + static_cast<long>(i), level.begin() + static_cast<long>(end));
            i = end + 1;
        }

    std::u16string out;
    int place = -1;
    for (const Seen& x : joined) {
        if (at && *at >= 0 && x.from == *at) place = static_cast<int>(out.size());
        out.push_back(x.c);
    }
    if (at) *at = place;
    return out;
}

}  // namespace pn::win32k
