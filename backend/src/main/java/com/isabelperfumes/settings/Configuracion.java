package com.isabelperfumes.settings;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;

@Entity
public class Configuracion {

    @Id
    @Column(name = "id")
    private Long id;

    @Column(name = "whatsapp")
    private String whatsapp;

    @Column(name = "instagram")
    private String instagram;

    @Column(name = "direccion")
    private String direccion;

    @Column(name = "horarios")
    private String horarios;

    @Column(name = "texto_retiro")
    private String textoRetiro;

    @Column(name = "hero_titulo")
    private String heroTitulo;

    @Column(name = "hero_subtitulo")
    private String heroSubtitulo;

    @Column(name = "sobre_texto")
    private String sobreTexto;

    public Configuracion() {
    }

    public Configuracion(Long id, String whatsapp, String instagram, String direccion,
            String horarios, String textoRetiro, String heroTitulo,
            String heroSubtitulo, String sobreTexto) {
        this.id = id;
        this.whatsapp = whatsapp;
        this.instagram = instagram;
        this.direccion = direccion;
        this.horarios = horarios;
        this.textoRetiro = textoRetiro;
        this.heroTitulo = heroTitulo;
        this.heroSubtitulo = heroSubtitulo;
        this.sobreTexto = sobreTexto;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getWhatsapp() {
        return whatsapp;
    }

    public void setWhatsapp(String whatsapp) {
        this.whatsapp = whatsapp;
    }

    public String getInstagram() {
        return instagram;
    }

    public void setInstagram(String instagram) {
        this.instagram = instagram;
    }

    public String getDireccion() {
        return direccion;
    }

    public void setDireccion(String direccion) {
        this.direccion = direccion;
    }

    public String getHorarios() {
        return horarios;
    }

    public void setHorarios(String horarios) {
        this.horarios = horarios;
    }

    public String getTextoRetiro() {
        return textoRetiro;
    }

    public void setTextoRetiro(String textoRetiro) {
        this.textoRetiro = textoRetiro;
    }

    public String getHeroTitulo() {
        return heroTitulo;
    }

    public void setHeroTitulo(String heroTitulo) {
        this.heroTitulo = heroTitulo;
    }

    public String getHeroSubtitulo() {
        return heroSubtitulo;
    }

    public void setHeroSubtitulo(String heroSubtitulo) {
        this.heroSubtitulo = heroSubtitulo;
    }

    public String getSobreTexto() {
        return sobreTexto;
    }

    public void setSobreTexto(String sobreTexto) {
        this.sobreTexto = sobreTexto;
    }
}