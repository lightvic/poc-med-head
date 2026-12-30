# language: fr
Fonctionnalité: Orienter une demande d'urgence vers un hôpital éligible
  Pour qu'un patient soit pris en charge rapidement
  En tant que service d'orientation des urgences
  Je veux proposer l'hôpital le plus proche qui a la spécialité demandée et un lit libre

  Scénario: Orienter vers l'hôpital éligible le plus proche
    Etant donné que Fred Brooks propose la cardiologie et dispose de 2 lits libres
    Etant donné que Julia Crusher propose la cardiologie et ne dispose d'aucun lit libre
    Quand une demande d'urgence en cardiologie est reçue près de Fred Brooks
    Alors Fred Brooks est proposé au patient
    Et un lit est réservé à Fred Brooks

  Scénario: Répondre quand aucun lit n'est libre
    Etant donné que Julia Crusher est le seul hôpital proposant la cardiologie pour cette demande
    Et que Julia Crusher ne dispose d'aucun lit libre
    Quand une demande d'urgence en cardiologie est reçue
    Alors le patient est informé qu'aucun hôpital ne peut l'accueillir
    Et aucun lit n'est réservé

  Scénario: Refuser une spécialité absente du référentiel NHS
    Etant donné que la spécialité demandée ne figure pas dans le référentiel NHS
    Quand une demande d'urgence pour cette spécialité est reçue
    Alors le patient est informé que la spécialité n'est pas reconnue
    Et aucun hôpital n'est proposé
    Et aucun lit n'est réservé

  Scénario: Ne pas attribuer deux fois le dernier lit disponible
    Etant donné que Fred Brooks propose la cardiologie et dispose d'un seul lit libre
    Quand deux demandes d'urgence distinctes en cardiologie sont reçues en même temps près de Fred Brooks
    Alors une seule demande reçoit une proposition de Fred Brooks
    Et un seul lit est réservé à Fred Brooks
    Et l'autre demande est informée qu'aucun hôpital ne peut l'accueillir
