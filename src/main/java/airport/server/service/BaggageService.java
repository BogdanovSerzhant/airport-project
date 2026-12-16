package airport.server.service;

import airport.common.Times;
import airport.common.dto.AddBagRequest;
import airport.common.dto.BaggageQuote;
import airport.common.model.Bag;
import airport.common.model.Booking;
import airport.common.model.FareType;
import airport.common.model.Flight;
import airport.server.Config;
import airport.server.dao.BagDAO;
import airport.server.dao.FareDAO;
import airport.server.dao.FlightDAO;
import airport.server.database.DatabaseConnection;
import airport.server.http.ApiException;
import airport.server.http.Session;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;

// Приём багажа на стойке: расчёт доплаты по весу и тарифу, бирки (§6.6).
public class BaggageService {
    private final BookingService bookings;
    private final BagDAO bagDAO = new BagDAO();
    private final FlightDAO flightDAO = new FlightDAO();
    private final FareDAO fareDAO = new FareDAO();

    public BaggageService(BookingService bookings) {
        this.bookings = bookings;
    }

    // Чистая функция: какое по счёту место (alreadyAccepted + 1), его вес и тариф → допуск и доплата.
    public static BaggageQuote quote(FareType fare, int alreadyAccepted, double weightKg) {
        if (weightKg <= 0) {
            return reject("Введите вес");
        }
        if (weightKg > Config.MAX_BAG_KG) {
            return reject("Место тяжелее 32 кг — оформите как груз");
        }
        int index = alreadyAccepted + 1;
        boolean inAllowance = index <= fare.getCheckedBags();
        double limit = inAllowance ? fare.getBagMaxKg() : Config.DEFAULT_BAG_LIMIT_KG;
        boolean overweight = weightKg > limit;
        double fee = (inAllowance ? 0 : Config.EXTRA_BAG_FEE) + (overweight ? Config.OVERWEIGHT_FEE : 0);
        return new BaggageQuote(true, null, inAllowance, overweight, fee);
    }

    private static BaggageQuote reject(String reason) {
        return new BaggageQuote(false, reason, false, false, 0);
    }

    public BaggageQuote quote(Session user, int bookingId, double weightKg) {
        return DatabaseConnection.read(c -> {
            Booking b = bookings.loadOwned(c, user, bookingId);
            return quote(fareDAO.fareType(c, b.getFareCode()), bagDAO.countAccepted(c, bookingId), weightKg);
        });
    }

    public List<Bag> list(Session user, int bookingId) {
        return DatabaseConnection.read(c -> {
            bookings.loadOwned(c, user, bookingId);
            return bagDAO.findByBooking(c, bookingId);
        });
    }

    public Bag add(Session user, int bookingId, AddBagRequest req) {
        requireStaff(user);
        synchronized (BookingService.LOCK) {
            return DatabaseConnection.inTransaction(c -> {
                Booking b = bookings.loadOwned(c, user, bookingId);
                if (!"CHECKED_IN".equals(b.getStatus())) {
                    throw new ApiException(409, "Багаж принимают после регистрации на рейс");
                }
                requireCounterOpen(flightDAO.findById(c, b.getFlightId()));
                BaggageQuote q = quote(fareDAO.fareType(c, b.getFareCode()), bagDAO.countAccepted(c, bookingId),
                        req.weightKg());
                if (!q.allowed()) {
                    throw new ApiException(400, q.reason());
                }
                if (q.fee() > 0 && !req.feePaid()) {
                    throw new ApiException(409, "Требуется доплата " + money(q.fee()) + " BYN");
                }
                Bag bag = new Bag();
                bag.setBookingId(bookingId);
                bag.setWeightKg(req.weightKg());
                bag.setFee(q.fee());
                bag.setStatus("ACCEPTED");
                bag.setAcceptedAt(Times.format(LocalDateTime.now()));
                bag.setAgentId(user.userId());
                return bagDAO.findById(c, bagDAO.insert(c, bag));
            });
        }
    }

    public void remove(Session user, int bagId) {
        requireStaff(user);
        synchronized (BookingService.LOCK) {
            DatabaseConnection.inTransaction(c -> {
                Bag bag = bagDAO.findById(c, bagId);
                if (bag == null) {
                    throw new ApiException(404, "Место багажа не найдено");
                }
                Booking b = bookings.loadOwned(c, user, bag.getBookingId());
                requireCounterOpen(flightDAO.findById(c, b.getFlightId()));
                bagDAO.delete(c, bagId);
                return null;
            });
        }
    }

    private static void requireStaff(Session user) {
        if (!"AGENT".equals(user.role()) && !"ADMIN".equals(user.role())) {
            throw new ApiException(403, "Недостаточно прав");
        }
    }

    // Рейс из HOME_CITY, стойка ещё не закрыта (now < effDep − COUNTER_CLOSE).
    private static void requireCounterOpen(Flight flight) {
        if (!Config.HOME_CITY.equals(flight.getDepartureCity())) {
            throw new ApiException(409, "Багаж принимают в аэропорту вылета");
        }
        LocalDateTime close = FlightTimes.effectiveDeparture(flight).minus(Config.COUNTER_CLOSE);
        if (!LocalDateTime.now().isBefore(close)) {
            throw new ApiException(409, "Стойка регистрации закрыта, багаж не принимается");
        }
    }

    private static String money(double v) {
        return v == Math.rint(v) ? String.valueOf((long) v) : String.format("%.2f", v).replace('.', ',');
    }
}
