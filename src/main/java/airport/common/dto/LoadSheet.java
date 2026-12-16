package airport.common.dto;

// Ведомость загрузки. booked — активные брони (без отменённых); checkedIn — прошли регистрацию (включая севших и не явившихся);
// bagsCount/bagsKg — багаж в статусе «принят» (снятый с рейса не считается).
public record LoadSheet(int booked, int checkedIn, int boarded, int noShow, int bagsCount, double bagsKg,
                        int capacityEconomy, int capacityBusiness) {
}
