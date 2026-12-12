package com.codivora.education.backend.devops.cicd;

final class BuildContext {
  private String image = "(none)";

  String image() {
    return image;
  }

  void setImage(String image) {
    this.image = image;
  }
}
