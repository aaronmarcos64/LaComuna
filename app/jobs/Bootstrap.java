package jobs;

import play.jobs.*;
import controllers.Application;

@OnApplicationStart
public class Bootstrap extends Job {

    @Override
    public void doJob() {
        Application.cargarDatosPrueba();
    }
}