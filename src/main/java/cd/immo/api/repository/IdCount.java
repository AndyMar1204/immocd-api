package cd.immo.api.repository;

/** Résultat d'un comptage groupé par identifiant. */
public interface IdCount {

    Long getId();

    Long getTotal();
}
