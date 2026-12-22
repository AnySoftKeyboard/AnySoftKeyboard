"""Helpers for Java targets and tests."""

load("@contrib_rules_jvm//java:defs.bzl", _java_junit5_test = "java_junit5_test")

def java_junit5_test(name, size = "small", tags = None, **kwargs):
    """Wrap contrib_rules_jvm java_junit5_test with default CI phase tags."""
    if tags == None:
        tags = ["ci:postmerge"] if size in ("large", "enormous") else ["ci:premerge"]
    _java_junit5_test(
        name = name,
        size = size,
        tags = tags,
        **kwargs,
    )
