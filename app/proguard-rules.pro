# jsoup und OkHttp verweisen auf Klassen, die es nur auf anderen Plattformen gibt
-dontwarn com.google.re2j.**
-dontwarn org.jspecify.annotations.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
-dontwarn org.graalvm.**
# Tink (über UnifiedPush) verweist auf reine Compile-Anmerkungen
-dontwarn com.google.errorprone.annotations.**
-dontwarn javax.annotation.**
-dontwarn com.google.api.client.**
-dontwarn org.joda.time.**
-dontwarn com.oracle.svm.**
